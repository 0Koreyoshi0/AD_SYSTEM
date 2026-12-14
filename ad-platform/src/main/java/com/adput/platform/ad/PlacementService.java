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
 * 投放应答规则（需求终稿 §1 + v1.1 §七）：广告主为「每条广告」设定愿意投放的广告位（+ 人群定向）。
 *
 * <p>硬约束：</p>
 * <ul>
 *   <li>投放位<b>可以一个都不选</b>——不选 = 全网任意站点任意广告位，由平台在媒体站请求时现场分配
 *       （见 {@code AdServeService}），这类广告落库 {@code slot_codes} 为空，命中后写绑定表；</li>
 *   <li>手工配置时每条广告**每个站点至多 1 个广告位**，跨站可以多选；这类广告按人工配置投，
 *       不参与自动分配、不写绑定表；</li>
 *   <li>广告位必须存在且处于开放状态；</li>
 *   <li>只有已获得投放资格（ONLINE / OFFLINE）的广告能配置；</li>
 *   <li>规则变更**不触发重新审核**，只记录变更时间与操作人，并作废旧占位（下次请求重新分配）。</li>
 * </ul>
 */
@Service
public class PlacementService {

    private final AdMapper adMapper;
    private final AdSlotMapper adSlotMapper;
    private final MediaSiteMapper mediaSiteMapper;
    private final AdSlotAssignmentService assignmentService;

    public PlacementService(AdMapper adMapper, AdSlotMapper adSlotMapper, MediaSiteMapper mediaSiteMapper,
                            AdSlotAssignmentService assignmentService) {
        this.adMapper = adMapper;
        this.adSlotMapper = adSlotMapper;
        this.mediaSiteMapper = mediaSiteMapper;
        this.assignmentService = assignmentService;
    }

    /**
     * @param slotCodes 空表示不选投放位（任意站点任意广告位，由平台现场分配）
     * @param target    为空表示不改人群定向（只改位置）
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
        // 不选投放位是合法配置：不需要校验「至少一个位」，也不做什么同站唯一校验（只有手配才校验）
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

        // slot_codes 允许落 NULL（不选位），而 updateById 会忽略 null 字段，这里必须显式 set
        com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad> update =
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad>()
                        .eq("id", adId)
                        .set("slot_codes", SlotCodesParser.toJson(normalized))
                        .set("placement_at", LocalDateTime.now())
                        .set("placement_by", operatorId);
        if (target != null) {
            update.set("target_json", TargetParser.toJson(target));
        }
        adMapper.update(null, update);
        // 规则变了，旧占位作废：可能从自动转手工（不写绑定），也可能换位
        assignmentService.release(adId);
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
