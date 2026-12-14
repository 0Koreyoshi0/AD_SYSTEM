package com.adput.platform.ad;

import com.adput.common.api.ErrorCode;
import com.adput.common.constant.AdStatus;
import com.adput.common.dto.AdTarget;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.identity.mapper.MediaSiteMapper;
import com.adput.platform.identity.model.MediaSite;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 投放应答规则（v1.1 §七）：广告主为「每条广告」设定愿意投放的广告位（+ 人群定向）。
 *
 * <p>硬约束：</p>
 * <ul>
 *   <li>每条广告**每个站点至多 1 个广告位**，跨站可以多选；</li>
 *   <li>广告位必须存在且处于开放状态；</li>
 *   <li>只有已获得投放资格（ONLINE / OFFLINE）的广告能配置；</li>
 *   <li>规则变更**不触发重新审核**，只记录变更时间与操作人。</li>
 * </ul>
 */
@Service
public class PlacementService {

    private final AdMapper adMapper;
    private final AdSlotMapper adSlotMapper;
    private final MediaSiteMapper mediaSiteMapper;

    public PlacementService(AdMapper adMapper, AdSlotMapper adSlotMapper, MediaSiteMapper mediaSiteMapper) {
        this.adMapper = adMapper;
        this.adSlotMapper = adSlotMapper;
        this.mediaSiteMapper = mediaSiteMapper;
    }

    /**
     * @param target 为空表示不改人群定向（只改位置）
     */
    public void setPlacement(long adId, long memberId, long operatorId, List<String> slotCodes, AdTarget target) {
        Ad ad = adMapper.selectById(adId);
        if (ad == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "广告不存在：" + adId);
        }
        if (!Long.valueOf(memberId).equals(ad.getMemberId())) {
            throw new BizException(ErrorCode.NO_PERMISSION, "该广告不属于当前会员，不能配置投放规则");
        }
        AdStatus status = AdStatus.valueOf(ad.getStatus());
        if (status != AdStatus.ONLINE && status != AdStatus.OFFLINE) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "只有已通过审核的广告可以配置投放位置，当前状态：" + status);
        }
        List<String> normalized = normalize(slotCodes);
        if (normalized.isEmpty()) {
            throw new BizException(ErrorCode.BIZ_RULE, "至少选择一个广告位，否则这条广告永远不会投放");
        }
        Set<String> sites = new LinkedHashSet<>();
        for (String slotCode : normalized) {
            AdSlot slot = adSlotMapper.selectBySlotCode(slotCode);
            if (slot == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "广告位不存在：" + slotCode);
            }
            if (slot.getStatus() == null || slot.getStatus() == 0) {
                throw new BizException(ErrorCode.BIZ_RULE, "广告位已关闭，不能投放：" + slotCode);
            }
            String siteCode = siteCodeOf(slot);
            if (!sites.add(siteCode)) {
                throw new BizException(ErrorCode.BIZ_RULE,
                        "同一站点只能选 1 个广告位：" + siteCode);
            }
        }

        Ad patch = new Ad();
        patch.setId(adId);
        patch.setSlotCodes(SlotCodesParser.toJson(normalized));
        patch.setPlacementAt(LocalDateTime.now());
        patch.setPlacementBy(operatorId);
        if (target != null) {
            patch.setTargetJson(TargetParser.toJson(target));
        }
        adMapper.updateById(patch);
    }

    /** 站点编码：从 media_site 反查，查不到时退化用 siteId 保证「同站唯一」仍然成立。 */
    private String siteCodeOf(AdSlot slot) {
        MediaSite site = slot.getMediaSiteId() == null ? null : mediaSiteMapper.selectById(slot.getMediaSiteId());
        return site == null || site.getSiteCode() == null
                ? "site-" + slot.getMediaSiteId()
                : site.getSiteCode();
    }

    private static List<String> normalize(List<String> slotCodes) {
        if (slotCodes == null) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String code : slotCodes) {
            if (code != null && !code.isBlank()) {
                unique.add(code.trim().toLowerCase());
            }
        }
        return new ArrayList<>(unique);
    }
}
