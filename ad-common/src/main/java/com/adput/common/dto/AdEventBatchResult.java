package com.adput.common.dto;

import java.math.BigDecimal;

/**
 * API-10 响应。
 *
 * @param accepted   已入库的新事件数
 * @param duplicated 幂等命中的重复事件数
 * @param rejected   校验不通过（如时间偏差过大）的事件数
 * @param totalCost  本批次实际计费金额
 */
public record AdEventBatchResult(int accepted, int duplicated, int rejected, BigDecimal totalCost) {
}
