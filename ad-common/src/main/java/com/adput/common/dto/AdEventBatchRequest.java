package com.adput.common.dto;

import java.util.List;

/**
 * API-10 事件批量上报（单批最多 50 条）。
 */
public record AdEventBatchRequest(String siteCode, List<AdEventItem> events) {
}
