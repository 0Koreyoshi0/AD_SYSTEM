package com.adput.platform.match;

import java.math.BigDecimal;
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
        scored.sort(Comparator.comparingDouble(ScoredAd::score).reversed()
                .thenComparing(ScoredAd::adId));
        int limit = topN <= 0 ? scored.size() : Math.min(topN, scored.size());
        return List.copyOf(scored.subList(0, limit));
    }

    static ScoredAd score(AdCandidate candidate, List<InterestTag> tags, BigDecimal maxBid) {
        List<String> reasons = new ArrayList<>();
        double match = matchScore(candidate, tags, reasons);
        double bidNorm = bidNorm(candidate.bidPrice(), maxBid);
        double ctrNorm = ctrNorm(candidate.clicks(), candidate.impressions());
        double score = 100 * (WEIGHT_MATCH * match + WEIGHT_BID * bidNorm + WEIGHT_CTR * ctrNorm);
        return new ScoredAd(candidate.adId(), round(score), reasons);
    }

    /** 相关性（0~1）：v1.1 作为参投门槛，也用于向广告主解释「为什么没投出去」。 */
    public static double relevance(AdCandidate candidate, List<InterestTag> tags) {
        return matchScore(candidate, tags == null ? List.of() : tags, new ArrayList<>());
    }

    static double matchScore(AdCandidate candidate, List<InterestTag> tags, List<String> reasons) {
        if (candidate.target() == null || candidate.target().isEmpty()) {
            reasons.add("NO_TARGET");
            return NO_TARGET_MATCH;
        }
        double categoryHit = 0d;
        if (candidate.target().categoryIds() != null) {
            for (Long categoryId : candidate.target().categoryIds()) {
                if (categoryId == null) {
                    continue;
                }
                String key = String.valueOf(categoryId);
                double weight = maxWeight(tags, "CATEGORY", key);
                if (weight > categoryHit) {
                    categoryHit = weight;
                    reasons.removeIf(r -> r.startsWith("CATEGORY:"));
                    reasons.add("CATEGORY:" + key);
                }
            }
        }
        double keywordHit = 0d;
        if (candidate.target().keywords() != null) {
            for (String keyword : candidate.target().keywords()) {
                if (keyword == null || keyword.isBlank()) {
                    continue;
                }
                double weight = maxWeight(tags, "KEYWORD", keyword.trim());
                if (weight > keywordHit) {
                    keywordHit = weight;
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
            return NO_HIT_MATCH;
        }
        return Math.min(best, 1d);
    }

    private static double maxWeight(List<InterestTag> tags, String tagType, String tagValue) {
        return tags.stream()
                .filter(tag -> tagType.equalsIgnoreCase(tag.tagType()))
                .filter(tag -> tag.tagValue() != null && tag.tagValue().equalsIgnoreCase(tagValue))
                .map(tag -> tag.weight() == null ? 0d : tag.weight().doubleValue())
                .max(Comparator.naturalOrder())
                .orElse(0d);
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
