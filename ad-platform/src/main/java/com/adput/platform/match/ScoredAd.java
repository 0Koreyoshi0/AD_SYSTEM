package com.adput.platform.match;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 打分结果。
 *
 * @param adId         广告 ID
 * @param score        0~100 的综合分
 * @param matchReasons 命中原因，便于运营解释「为什么推这条」
 * @param lastActiveAt 命中标签里最近的一次活跃时间；无命中为 null，排序时视为最旧
 */
public record ScoredAd(long adId, double score, List<String> matchReasons, LocalDateTime lastActiveAt) {

    public ScoredAd(long adId, double score, List<String> matchReasons) {
        this(adId, score, matchReasons, null);
    }
}
