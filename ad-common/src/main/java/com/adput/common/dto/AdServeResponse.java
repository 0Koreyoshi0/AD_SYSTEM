package com.adput.common.dto;

import java.util.List;

/**
 * API-09 投放响应。
 *
 * @param requestId 请求追踪号
 * @param fallback  是否走的兜底逻辑
 * @param ads       按 score 降序的广告
 */
public record AdServeResponse(String requestId, boolean fallback, List<AdServeItem> ads) {
}
