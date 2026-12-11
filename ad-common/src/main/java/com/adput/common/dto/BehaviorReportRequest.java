package com.adput.common.dto;

import java.time.LocalDateTime;

/**
 * API-03 行为上报请求：电商站把本地浏览行为异步推给平台，用于兴趣建模。
 *
 * @param siteCode     来源站点
 * @param uid          全局 UID（降级时可能为 null，平台按 40401 处理）
 * @param itemId       商品/内容 ID
 * @param itemName     名称
 * @param categoryId   类目 ID
 * @param categoryName 类目名（用于生成 CATEGORY 标签）
 * @param keywords     关键词，逗号分隔
 * @param staySeconds  停留秒数
 * @param eventTime    行为发生时间
 */
public record BehaviorReportRequest(String siteCode, String uid, String itemId, String itemName,
                                    String categoryId, String categoryName, String keywords,
                                    Integer staySeconds, LocalDateTime eventTime) {
}
