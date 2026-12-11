package com.adput.news.event;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 本地事件对账表（ad_news.event_local）：先落本地，再异步刷给平台。 */
@TableName("event_local")
public class LocalEvent {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String eventId;
    private Long adId;
    private String eventType;
    private LocalDateTime occurredAt;
    private Integer synced;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public Long getAdId() { return adId; }
    public void setAdId(Long adId) { this.adId = adId; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime occurredAt) { this.occurredAt = occurredAt; }
    public Integer getSynced() { return synced; }
    public void setSynced(Integer synced) { this.synced = synced; }
}
