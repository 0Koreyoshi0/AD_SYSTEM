package com.adput.common.dto;

import java.util.List;

/**
 * API-03 响应：档案是否更新、本次变化了哪些标签。
 */
public record BehaviorReportResult(boolean profileUpdated, List<String> changedTags) {
}
