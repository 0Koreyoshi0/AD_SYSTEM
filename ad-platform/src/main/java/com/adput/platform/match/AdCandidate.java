package com.adput.platform.match;

import com.adput.common.dto.AdTarget;

import java.math.BigDecimal;

/**
 * 召回得到的候选广告（打分只依赖这些字段，便于纯单测）。
 */
public record AdCandidate(long adId, String title, String creativeUrl, String landingUrl,
                          BigDecimal bidPrice, long impressions, long clicks, AdTarget target) {
}
