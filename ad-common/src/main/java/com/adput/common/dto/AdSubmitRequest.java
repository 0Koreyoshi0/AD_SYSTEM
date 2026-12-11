package com.adput.common.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 广告提交/重投请求（API-06）。
 *
 * <p>{@code adId} 非空表示重投已有广告（仅 REJECTED/OFFLINE 允许）。</p>
 */
public record AdSubmitRequest(Long memberId, Long advertiserId, String title, String description,
                              String creativeType, String creativeUrl, String landingUrl,
                              String billingType, BigDecimal bidPrice, BigDecimal budgetTotal,
                              LocalDateTime scheduleStart, LocalDateTime scheduleEnd, AdTarget target, Long adId) {
}
