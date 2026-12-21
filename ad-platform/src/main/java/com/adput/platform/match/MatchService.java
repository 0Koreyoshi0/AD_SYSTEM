package com.adput.platform.match;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 精准投放打分（纯函数，无 IO）：
 *
 * <pre>score = 100 * (0.6 * match + 0.2 * bidNorm + 0.2 * ctrNorm)</pre>
 *
 * <ul>
 *   <li>match：类目命中取最高类目权重/100；关键词命中取最高关键词权重×0.8/100；取两者大者</li>
 *   <li>无定向广告：match 固定 0.3</li>
 *   <li>ctrNorm = (clicks+1)/(impressions+100)，把新广告的 CTR 拉回中性，避免「没曝光就没机会」</li>
 *   <li>bidNorm = bid/maxBid（同批候选内归一）；maxBid=0 时该分项取 0</li>
 * </ul>
 *
 * <p>排序口径：<b>命中标签越是最近看过的越优先</b>；最近活跃时间相同（或都无命中）时才按 score 排。
 * 否则「刚看过的商品」会被出价更高、但很久以前看过的老兴趣挤掉（例如看了一堆咖啡机，第二个位却还是手机）。</p>
 */
public final class MatchService {

    public static final double WEIGHT_MATCH = 0.6;
    public static final double WEIGHT_BID = 0.2;
    public static final double WEIGHT_CTR = 0.2;
    public static final double NO_TARGET_MATCH = 0.3;
    public static final double NO_HIT_MATCH = 0.1;
    private static final double KEYWORD_DISCOUNT = 0.8;

    private MatchService() {
    }

    public static List<ScoredAd> rank(List<AdCandidate> candidates, List<InterestTag> tags, int topN) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        List<InterestTag> interestTags = tags == null ? List.of() : tags;
        BigDecimal maxBid = candidates.stream()
                .map(AdCandidate::bidPrice)
                .filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);

        List<ScoredAd> scored = new ArrayList<>(candidates.size());
        for (AdCandidate candidate : candidates) {
            scored.add(score(candidate, interestTags, maxBid));
        }
        // 先按命中标签最近活跃时间降序（无命中排最后），再按评分降序
        scored.sort(Comparator.comparing(ScoredAd::lastActiveAt,
                        Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
                .thenComparing(Comparator.comparingDouble(ScoredAd::score).reversed())
                .thenComparing(ScoredAd::adId));
        int limit = topN <= 0 ? scored.size() : Math.min(topN, scored.size());
        return List.copyOf(scored.subList(0, limit));
    }

    static ScoredAd score(AdCandidate candidate, List<InterestTag> tags, BigDecimal maxBid) {
        List<String> reasons = new ArrayList<>();
        MatchDetail detail = matchScore(candidate, tags, reasons);
        double bidNorm = bidNorm(candidate.bidPrice(), maxBid);
        double ctrNorm = ctrNorm(candidate.clicks(), candidate.impressions());
        double score = 100 * (WEIGHT_MATCH * detail.score() + WEIGHT_BID * bidNorm + WEIGHT_CTR * ctrNorm);
        return new ScoredAd(candidate.adId(), round(score), reasons, detail.lastActiveAt());
    }

    /** 相关性（0~1）：v1.1 作为参投门槛，也用于向广告主解释「为什么没投出去」。 */
    public static double relevance(AdCandidate candidate, List<InterestTag> tags) {
        return matchScore(candidate, tags == null ? List.of() : tags, new ArrayList<>()).score();
    }

    /** 相关性打分结果：分数 + 命中标签里最近的一次活跃时间（无命中为 null）。 */
    record MatchDetail(double score, LocalDateTime lastActiveAt) {
    }

    static MatchDetail matchScore(AdCandidate candidate, List<InterestTag> tags, List<String> reasons) {
        if (candidate.target() == null || candidate.target().isEmpty()) {
            reasons.add("NO_TARGET");
            return new MatchDetail(NO_TARGET_MATCH, null);
        }
        double categoryHit = 0d;
        InterestTag categoryBest = null;
        if (candidate.target().categoryIds() != null) {
            for (Long categoryId : candidate.target().categoryIds()) {
                if (categoryId == null) {
                    continue;
                }
                String key = String.valueOf(categoryId);
                InterestTag hit = bestTag(tags, "CATEGORY", key);
                if (weightOf(hit) > categoryHit) {
                    categoryHit = weightOf(hit);
                    categoryBest = hit;
                    reasons.removeIf(r -> r.startsWith("CATEGORY:"));
                    reasons.add("CATEGORY:" + key);
                }
            }
        }
        double keywordHit = 0d;
        InterestTag keywordBest = null;
        if (candidate.target().keywords() != null) {
            for (String keyword : candidate.target().keywords()) {
                if (keyword == null || keyword.isBlank()) {
                    continue;
                }
                InterestTag hit = bestTag(tags, "KEYWORD", keyword.trim());
                if (weightOf(hit) > keywordHit) {
                    keywordHit = weightOf(hit);
                    keywordBest = hit;
                    reasons.removeIf(r -> r.startsWith("KEYWORD:"));
                    reasons.add("KEYWORD:" + keyword.trim());
                }
            }
        }
        double categoryScore = categoryHit / 100d;
        double keywordScore = keywordHit / 100d * KEYWORD_DISCOUNT;
        double best = Math.max(categoryScore, keywordScore);
        if (best <= 0d) {
            reasons.add("NO_HIT");
            return new MatchDetail(NO_HIT_MATCH, null);
        }
        // 取真正胜出的那一维（类目 / 关键词）对应标签的活跃时间
        InterestTag winner = categoryScore >= keywordScore ? categoryBest : keywordBest;
        return new MatchDetail(Math.min(best, 1d), winner == null ? null : winner.lastActiveAt());
    }

    /** 同一 (类型, 值) 可能有多行（不同来源），取权重最高的那条，带上它的活跃时间。 */
    private static InterestTag bestTag(List<InterestTag> tags, String tagType, String tagValue) {
        return tags.stream()
                .filter(tag -> tagType.equalsIgnoreCase(tag.tagType()))
                .filter(tag -> tag.tagValue() != null && tag.tagValue().equalsIgnoreCase(tagValue))
                .max(Comparator.comparingDouble(MatchService::weightOf))
                .orElse(null);
    }

    private static double weightOf(InterestTag tag) {
        return tag == null || tag.weight() == null ? 0d : tag.weight().doubleValue();
    }

    static double bidNorm(BigDecimal bidPrice, BigDecimal maxBid) {
        if (bidPrice == null || maxBid == null || maxBid.compareTo(BigDecimal.ZERO) <= 0) {
            return 0d;
        }
        return bidPrice.doubleValue() / maxBid.doubleValue();
    }

    static double ctrNorm(long clicks, long impressions) {
        return (clicks + 1d) / (impressions + 100d);
    }

    private static double round(double value) {
        return Math.round(value * 100d) / 100d;
    }
}
