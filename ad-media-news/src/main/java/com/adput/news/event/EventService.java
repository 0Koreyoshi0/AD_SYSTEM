package com.adput.news.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 事件上报：先写本地 `event_local`（synced=0），再攒批刷给平台。
 * 平台不可达时事件不丢，下次 flush 继续重试。
 */
@Service
public class EventService {

    private static final Logger log = LoggerFactory.getLogger(EventService.class);
    private static final int BATCH_SIZE = 50;

    private final LocalEventMapper localEventMapper;
    private final PlatformEventClient platformEventClient;

    public EventService(LocalEventMapper localEventMapper, PlatformEventClient platformEventClient) {
        this.localEventMapper = localEventMapper;
        this.platformEventClient = platformEventClient;
    }

    /** 落本地（幂等：event_id 唯一）并返回是否新增。 */
    public boolean enqueue(Long adId, String eventType, String eventId, LocalDateTime occurredAt) {
        if (adId == null || adId <= 0) {
            return false;
        }
        LocalEvent event = new LocalEvent();
        event.setEventId(eventId == null || eventId.isBlank() ? UUID.randomUUID().toString() : eventId);
        event.setAdId(adId);
        event.setEventType(eventType);
        event.setOccurredAt(occurredAt == null ? LocalDateTime.now() : occurredAt);
        event.setSynced(0);
        try {
            localEventMapper.insert(event);
            return true;
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return false;
        }
    }

    /** 攒批上送，返回本次是否全部成功。 */
    public boolean flush() {
        List<LocalEvent> pending = localEventMapper.selectUnsynced(BATCH_SIZE);
        if (pending.isEmpty()) {
            return true;
        }
        try {
            platformEventClient.send(pending);
            for (LocalEvent event : pending) {
                localEventMapper.markSynced(event.getId());
            }
            return true;
        } catch (RuntimeException e) {
            log.warn("事件上报失败，保留 synced=0 待重试：{} 条，cause={}", pending.size(), e.toString());
            return false;
        }
    }

    /** 每 500ms 刷一次，最多 50 条一次。 */
    @Scheduled(fixedDelayString = "${adput.news.flush-delay-millis:500}")
    public void scheduledFlush() {
        flush();
    }
}
