package com.adput.common.dto;

import java.time.LocalDateTime;

/**
 * 单条广告事件。
 *
 * @param eventId    媒体站生成的幂等键
 * @param adId       广告 ID
 * @param slotId     广告位 ID
 * @param uid        全局 UID（可为空）
 * @param eventType  IMPRESSION / CLICK
 * @param requestId  投放请求 ID（对账用）
 * @param sessionId  会话 ID（频次控制用）
 * @param occurredAt 事件发生时间（与服务器时间偏差超 10 分钟会被拒）
 */
public record AdEventItem(String eventId, Long adId, Long slotId, String uid, String eventType,
                          String requestId, String sessionId, LocalDateTime occurredAt) {
}
