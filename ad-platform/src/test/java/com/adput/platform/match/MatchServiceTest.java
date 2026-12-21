package com.adput.platform.match;

import com.adput.common.dto.AdTarget;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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

    private static InterestTag tag(String type, String value, String weight, LocalDateTime lastActiveAt) {
        return new InterestTag(type, value, new BigDecimal(weight), lastActiveAt);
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

    @Test
    void rank_命中标签越近期_越优先_即便出价更低() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 22, 10, 0);
        // 手机：1 小时前看的，出价最高；炒锅：刚刚看的，出价低
        AdCandidate phone = candidate(1L, "12.50", 108, 19,
                new AdTarget(List.of(), List.of("手机"), List.of(), List.of()));
        AdCandidate wok = candidate(5L, "8.00", 30, 5,
                new AdTarget(List.of(), List.of("炒锅"), List.of(), List.of()));
        List<InterestTag> tags = List.of(
                tag("KEYWORD", "手机", "85", now.minusHours(1)),
                tag("KEYWORD", "炒锅", "100", now.minusMinutes(1)));

        List<ScoredAd> ranked = MatchService.rank(List.of(phone, wok), tags, 10);

        assertEquals(5L, ranked.get(0).adId(), "最近看过的商品应优先，而不是出价最高的");
        assertEquals(1L, ranked.get(1).adId());
    }

    @Test
    void rank_都没命中时_按评分排() {
        AdCandidate cheap = candidate(2L, "5.00", 0, 0,
                new AdTarget(List.of(), List.of("平板"), List.of(), List.of()));
        AdCandidate pricey = candidate(3L, "12.50", 0, 0,
                new AdTarget(List.of(), List.of("耳机"), List.of(), List.of()));

        List<ScoredAd> ranked = MatchService.rank(List.of(cheap, pricey),
                List.of(tag("KEYWORD", "手机", "100")), 10);

        assertEquals(3L, ranked.get(0).adId(), "都不命中时按评分（出价高者先）");
    }
}
