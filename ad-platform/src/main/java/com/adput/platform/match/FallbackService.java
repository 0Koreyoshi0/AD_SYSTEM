package com.adput.platform.match;

import com.adput.common.dto.AdServeItem;
import com.adput.platform.ad.AdSlotAssignmentService;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 可投池（需求终稿 §2 第②级兜底）：本位能投的广告按「出价 / CTR」排序。
 *
 * <p>入池条件：{@code status=ONLINE} ∧ 排期内 ∧ 预算未耗尽 ∧ 命中该位（没选投放位的广告算命中任意位），
 * 且<b>没在本站其它广告位占位</b>——同一条广告在同一个站点最多只占一个位。</p>
 *
 * <p>池子也空时返回空列表：媒体站渲染平台占位素材（第三级兜底创意由
 * {@link PlatformFallbackCreative} 决定有没有配置）。</p>
 */
@Service
public class FallbackService {

    private static final int MAX_PICK = 10;

    private final AdMapper adMapper;
    private final AdSlotMapper adSlotMapper;
    private final AdSlotAssignmentService assignmentService;

    public FallbackService(AdMapper adMapper, AdSlotMapper adSlotMapper,
                           AdSlotAssignmentService assignmentService) {
        this.adMapper = adMapper;
        this.adSlotMapper = adSlotMapper;
        this.assignmentService = assignmentService;
    }

    /** 可投池：已按「出价倒序 → CTR 倒序 → id」排好，调用方直接取前 N 条。 */
    public List<Ad> pool(String slotCode, String uid, int limit) {
        String code = slotCode == null ? "" : slotCode.trim().toLowerCase();
        AdSlot slot = code.isEmpty() ? null : adSlotMapper.selectBySlotCode(code);
        // 位不存在时也允许按 slotCode 过滤（历史数据 / 用例里临时造的位），只是没站点信息、
        // 也就谈不上「本站占位」——真实投放路径一定查得到位。
        Set<Long> occupiedElsewhere = slot == null || slot.getMediaSiteId() == null
                ? Set.of()
                : assignmentService.occupiedElsewhereIds(uid, slot.getMediaSiteId(), code);

        List<Ad> ads = adMapper.selectOnlineCandidates(LocalDateTime.now());
        if (ads.isEmpty()) {
            return List.of();
        }
        int size = Math.min(Math.max(limit, 1), MAX_PICK);
        return ads.stream()
                .filter(ad -> RecallService.placementMatches(ad, code))
                .filter(ad -> ad.getId() != null && !occupiedElsewhere.contains(ad.getId()))
                .sorted(Comparator.comparing(Ad::getBidPrice,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Comparator.comparingDouble(FallbackService::ctrOf).reversed())
                        .thenComparing(Ad::getId))
                .limit(size)
                .collect(Collectors.toList());
    }

    /** CTR（与 {@link MatchService} 同一个算法，含新广告的中性化处理）。 */
    private static double ctrOf(Ad ad) {
        return MatchService.ctrNorm(ad.getClicks() == null ? 0L : ad.getClicks(),
                ad.getImpressions() == null ? 0L : ad.getImpressions());
    }

    /** 只取渲染字段（媒体站视角）。 */
    public List<AdServeItem> pick(String slotCode, String uid, int limit) {
        return pool(slotCode, uid, limit).stream()
                .map(ad -> new AdServeItem(ad.getId(), ad.getTitle(), ad.getCreativeUrl(), ad.getLandingUrl()))
                .collect(Collectors.toList());
    }
}
