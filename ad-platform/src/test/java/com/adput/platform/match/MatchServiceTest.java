package com.adput.platform.match;

import com.adput.common.dto.AdTarget;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 打分纯单测：不连库，覆盖公式各分量。 */
class MatchServiceTest {

    private static AdCandidate candidate(long adId, String bid, long impressions, long clicks, AdTarget target) {
        return new AdCandidate(adId, "广告" + adId, "https://img/" + adId, "http://land/" + adId,
                new BigDecimal(bid), impressions, clicks, target);
    }

    private static InterestTag tag(String type, String value, String weight) {
        return new InterestTag(type, value, new BigDecimal(weight));
    }

    @Test
    void rank_类目命中权重高_排第一() {
        AdCandidate hit = candidate(1L, "5.00", 100, 1,
                new AdTarget(List.of(6L), List.of(), List.of(), List.of()));
        AdCandidate miss = candidate(2L, "10.00", 100, 1,
                new AdTarget(List.of(9L), List.of(), List.of(), List.of()));

        List<ScoredAd> ranked = MatchService.rank(List.of(miss, hit),
                List.of(tag("CATEGORY", "6", "80")), 10);

        assertEquals(1L, ranked.get(0).adId(), "类目高权重命中的广告应排第一");
        assertTrue(ranked.get(0).matchReasons().contains("CATEGORY:6"));
    }

    @Test
    void rank_无定向广告_得基础分0_3() {
        AdCandidate plain = candidate(3L, "10.00", 100, 1, new AdTarget(List.of(), List.of(), List.of(), List.of()));
        ScoredAd scored = MatchService.rank(List.of(plain), List.of(tag("CATEGORY", "6", "100")), 10).get(0);

        // match=0.3, bidNorm=1.0（唯一候选即最高价）, ctrNorm=(1+1)/(100+100)=0.01
        double expected = 100 * (0.6 * 0.3 + 0.2 * 1.0 + 0.2 * 0.01);
        assertEquals(expected, scored.score(), 0.01);
        assertTrue(scored.matchReasons().contains("NO_TARGET"));
    }

    @Test
    void rank_出价相同时_CTR高者优先() {
        AdCandidate highCtr = candidate(4L, "5.00", 1000, 100,
                new AdTarget(List.of(6L), List.of(), List.of(), List.of()));
        AdCandidate lowCtr = candidate(5L, "5.00", 0, 0,
                new AdTarget(List.of(6L), List.of(), List.of(), List.of()));

        List<ScoredAd> ranked = MatchService.rank(List.of(lowCtr, highCtr),
                List.of(tag("CATEGORY", "6", "50")), 10);

        assertEquals(4L, ranked.get(0).adId(), "同价时 CTR 高者应优先");
    }

    @Test
    void rank_关键词命中_按0_8折扣计算match() {
        AdCandidate keywordHit = candidate(6L, "10.00", 0, 0,
                new AdTarget(List.of(), List.of("手机"), List.of(), List.of()));
        ScoredAd scored = MatchService.rank(List.of(keywordHit), List.of(tag("KEYWORD", "手机", "100")), 10).get(0);

        // match = 100/100 * 0.8 = 0.8；bidNorm=1；ctrNorm=(0+1)/(0+100)=0.01
        double expected = 100 * (0.6 * 0.8 + 0.2 * 1.0 + 0.2 * 0.01);
        assertEquals(expected, scored.score(), 0.01);
        assertTrue(scored.matchReasons().contains("KEYWORD:手机"));
    }

    @Test
    void rank_topN限制_只返回N条() {
        List<AdCandidate> candidates = List.of(
                candidate(7L, "10.00", 0, 0, new AdTarget(List.of(6L), List.of(), List.of(), List.of())),
                candidate(8L, "5.00", 0, 0, new AdTarget(List.of(6L), List.of(), List.of(), List.of())),
                candidate(9L, "1.00", 0, 0, new AdTarget(List.of(6L), List.of(), List.of(), List.of())));

        List<ScoredAd> ranked = MatchService.rank(candidates, List.of(tag("CATEGORY", "6", "90")), 2);

        assertEquals(2, ranked.size());
        assertTrue(ranked.get(0).score() >= ranked.get(1).score(), "必须按 score 降序");
    }
}
