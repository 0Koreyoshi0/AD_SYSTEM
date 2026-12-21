package com.adput.platform.match;

import com.adput.common.dto.AdServeItem;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.AdSlotAssignmentService;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.interest.InterestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 投放选品与现场分配（需求终稿 §2）。
 *
 * <p>三级兜底，任何一级都不许破坏「同一条广告在同一个站点最多只占一个广告位」：</p>
 * <ol>
 *   <li>定向候选：召回 + 打分排序（0.6·match + 0.2·bidNorm + 0.2·ctrNorm，match 仍是门槛），
 *       按序逐条往下，跳过已在本站其它位占位的广告，取第一条通过者；</li>
 *   <li>可投池：定向耗尽后按出价 / CTR 取第一条本站未占位的（等价旧版 fallback 填充）；
 *       未登录请求不走画像，直接从可投池随机取一条；</li>
 *   <li>平台兜底创意：池子也空时由平台出占位素材，没配置才回空列表。</li>
 * </ol>
 *
 * <p>命中后：自动投放的广告（{@code slot_codes} 为空）upsert 绑定；手工配置的广告不写绑定表。</p>
 */
@Service
public class AdServeService {

    /** 可投池每次取的最大条数（与 FallbackService 的上限一致）。 */
    private static final int POOL_SIZE = 10;

    private static final Logger log = LoggerFactory.getLogger(AdServeService.class);

    private final RecallService recallService;
    private final FallbackService fallbackService;
    private final InterestService interestService;
    private final AdMapper adMapper;
    private final AdSlotAssignmentService assignmentService;
    private final PlatformFallbackCreative platformFallbackCreative;
    private final double minMatch;

    public AdServeService(RecallService recallService, FallbackService fallbackService,
                          InterestService interestService, AdMapper adMapper,
                          AdSlotAssignmentService assignmentService,
                          PlatformFallbackCreative platformFallbackCreative,
                          @org.springframework.beans.factory.annotation.Value(
                                  "${adput.platform.min-match:0.3}") double minMatch) {
        this.recallService = recallService;
        this.fallbackService = fallbackService;
        this.interestService = interestService;
        this.adMapper = adMapper;
        this.assignmentService = assignmentService;
        this.platformFallbackCreative = platformFallbackCreative;
        this.minMatch = minMatch;
    }

    /** 一次投放决策的结果（写请求日志 + 回给媒体站）。 */
    public record Decision(boolean fallback, List<AdServeItem> items, String reason,
                           int candidateCnt, int invitedCnt) {
    }

    /**
     * @param slot    请求的广告位（已确认存在且开放）
     * @param slotCode 规范化后的广告位编码
     * @param uid     用户 UID，空表示未登录（不做画像，随机选）
     * @param limit   本次最多返回几条（由广告位容量收敛）
     */
    public Decision decide(AdSlot slot, String slotCode, String uid, String region, Integer hour, int limit) {
        LocalDateTime now = LocalDateTime.now();
        String code = normalize(slotCode);
        long siteId = slot.getMediaSiteId() == null ? 0L : slot.getMediaSiteId();
        boolean anonymous = isBlank(uid);
        List<InterestTag> tags = tagsOf(uid);
        List<InterestTag> sessionTags = sessionTagsOf(uid);
        int max = Math.max(limit, 1);

        List<AdCandidate> candidates = anonymous
                ? List.of()
                : recallService.recall(code, uid, now, region, hour);
        List<AdCandidate> invited = candidates.stream()
                .filter(candidate -> MatchService.relevance(candidate, tags) >= minMatch)
                .collect(Collectors.toList());
        String userKey = anonymous ? AdSlotAssignmentService.ANON_UID : uid;
        Set<Long> occupiedElsewhere = assignmentService.occupiedElsewhereIds(userKey, siteId, code);

        // ① 定向候选：会话层（最近一次行为）→ 长期层（长期画像），层优先于分数
        if (!anonymous) {
            List<AdCandidate> sessionInvited = sessionTags.isEmpty()
                    ? List.of()
                    : candidates.stream()
                            .filter(candidate -> MatchService.relevance(candidate, sessionTags) >= minMatch)
                            .collect(Collectors.toList());
            List<Long> picked = new ArrayList<>(max);
            pickInto(picked, sessionInvited, tags, occupiedElsewhere, max);
            if (picked.size() < max) {
                List<AdCandidate> longTerm = invited.stream()
                        .filter(candidate -> !sessionInvited.contains(candidate))
                        .collect(Collectors.toList());
                pickInto(picked, longTerm, tags, occupiedElsewhere, max);
            }
            List<AdServeItem> items = bind(userKey, picked, siteId, code, AdSlotAssignmentService.SOURCE_MATCH);
            if (!items.isEmpty()) {
                return new Decision(false, items, null, candidates.size(), invited.size());
            }
        }

        // ② 可投池：出价 / CTR 排序；未登录则在池子里随机挑
        List<Ad> pool = fallbackService.pool(code, userKey, Math.max(max, POOL_SIZE));
        List<Long> candidateIds = anonymous
                ? randomPick(pool, max)
                : pool.stream().limit(max).map(Ad::getId).collect(Collectors.toList());
        String source = anonymous ? AdSlotAssignmentService.SOURCE_RANDOM
                : AdSlotAssignmentService.SOURCE_FALLBACK;
        List<AdServeItem> items = bind(userKey, candidateIds, siteId, code, source);
        if (!items.isEmpty()) {
            return new Decision(true, items, fallbackReason(anonymous, candidates.size(), invited.size()),
                    candidates.size(), invited.size());
        }

        // ③ 平台兜底创意；没配置就回空，由媒体站渲染占位素材
        Optional<AdServeItem> creative = platformFallbackCreative.creative();
        if (creative.isPresent()) {
            log.info("可投池为空（位 {}），使用平台兜底创意", code);
            return new Decision(true, List.of(creative.get()), "可投池为空，使用平台兜底创意",
                    candidates.size(), invited.size());
        }
        return new Decision(true, List.of(), "可投池为空，无法兜底", candidates.size(), invited.size());
    }

    /** 某一相关性层内按分数取，跳过本站其它位已占的；取满 max 为止。 */
    private void pickInto(List<Long> picked, List<AdCandidate> candidates, List<InterestTag> tags,
                          Set<Long> occupiedElsewhere, int max) {
        if (candidates.isEmpty()) {
            return;
        }
        for (ScoredAd scored : MatchService.rank(candidates, tags, Integer.MAX_VALUE)) {
            if (picked.size() >= max) {
                break;
            }
            if (occupiedElsewhere.contains(scored.adId())) {
                continue;
            }
            picked.add(scored.adId());
        }
    }

    /** 命中即占位：自动投放的广告写绑定，手工配置的广告按人工配置投、不写绑定表。 */
    private List<AdServeItem> bind(String uid, List<Long> adIds, long siteId, String slotCode, String source) {
        List<AdServeItem> items = new ArrayList<>(adIds.size());
        for (Long adId : adIds) {
            Ad ad = adId == null ? null : adMapper.selectById(adId);
            if (ad == null) {
                continue;
            }
            if (RecallService.autoPlaced(ad)) {
                assignmentService.occupy(uid, ad.getId(), siteId, slotCode, source);
            }
            items.add(new AdServeItem(ad.getId(), ad.getTitle(), ad.getCreativeUrl(), ad.getLandingUrl()));
        }
        return items;
    }

    /** 未登录随机：随机也必须守「每站至多一位」，故只在传入的（已过滤）池子里洗牌。 */
    private List<Long> randomPick(List<Ad> pool, int max) {
        if (pool.isEmpty()) {
            return List.of();
        }
        List<Ad> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, ThreadLocalRandom.current());
        return shuffled.stream().limit(max).map(Ad::getId).collect(Collectors.toList());
    }

    private String fallbackReason(boolean anonymous, int candidateCnt, int invitedCnt) {
        if (anonymous) {
            return "未登录请求，按可投池随机分配";
        }
        if (candidateCnt == 0) {
            return "无候选广告（排期/地域/时段不命中）";
        }
        if (invitedCnt == 0) {
            return "相关性未达门槛，走兜底";
        }
        return "候选都已在其它广告位占位，走兜底";
    }

    /**
     * 投放打分专用标签：用「长期画像 + 最近活跃放大」的口径，
     * 这样用户刚看过的类目能立刻参投，不必等长期权重累积。
     * 兴趣视图（/api/interest/**）仍展示长期权重，两者口径不同。
     */
    private List<InterestTag> tagsOf(String uid) {
        if (isBlank(uid)) {
            return List.of();
        }
        try {
            // 带上活跃时间：排序时「最近看过的商品」优先，避免被出价高的老兴趣挤掉
            return interestService.servingTagsWithTime(uid).stream()
                    .map(tag -> new InterestTag(tag.tagType(), tag.tagValue(), tag.weight(), tag.lastActiveAt()))
                    .collect(Collectors.toList());
        } catch (BizException e) {
            // 档案不存在等业务异常一律按「无兴趣」处理：出广告不能因为画像缺失而失败
            return List.of();
        }
    }

    /**
     * 会话标签：最近一次行为上报带出来的标签，用于相关性分层的第一层。
     * 会话过期 / 画像缺失都按「没有会话标签」处理，投放自动回落到长期层。
     */
    private List<InterestTag> sessionTagsOf(String uid) {
        if (isBlank(uid)) {
            return List.of();
        }
        try {
            return interestService.sessionTagsWithTime(uid).stream()
                    .map(tag -> new InterestTag(tag.tagType(), tag.tagValue(), tag.weight(), tag.lastActiveAt()))
                    .collect(Collectors.toList());
        } catch (BizException e) {
            return List.of();
        }
    }

    private static String normalize(String slotCode) {
        return slotCode == null ? "" : slotCode.trim().toLowerCase();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
