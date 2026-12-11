package com.adput.common.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 广告提交请求（API-06）。 */
public record AdSubmitRequest(Long memberId, Long advertiserId, String title, String description,
                              String creativeType, String creativeUrl, String landingUrl,
                              String billingType, BigDecimal bidPrice, BigDecimal budgetTotal,
                              LocalDateTime scheduleStart, LocalDateTime scheduleEnd, AdTarget target) {
}
