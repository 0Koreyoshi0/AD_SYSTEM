package com.adput.platform.billing;

import com.adput.common.constant.EventType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 同会话同广告同类型只计费一次，防刷。
 *
 * <p>用进程内 Map 即可：单实例部署、故障重启丢计数只影响极少量重复计费，
 * 而引入 Redis 会给课程实验加一个不必要的中间件。</p>
 */
@Component
public class FrequencyGuard {

    private static final long TTL_MILLIS = 60 * 60 * 1000L;
    private static final int MAX_ENTRIES = 100_000;

    private final Map<String, Long> seen = new ConcurrentHashMap<>();

    public boolean allow(String uid, long adId, EventType eventType, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return true;
        }
        String key = (uid == null ? "-" : uid) + "|" + adId + "|" + eventType + "|" + sessionId;
        long now = System.currentTimeMillis();
        cleanupIfNeeded(now);
        Long previous = seen.putIfAbsent(key, now);
        if (previous == null) {
            return true;
        }
        if (now - previous > TTL_MILLIS) {
            seen.put(key, now);
            return true;
        }
        return false;
    }

    private void cleanupIfNeeded(long now) {
        if (seen.size() < MAX_ENTRIES) {
            return;
        }
        seen.entrySet().removeIf(entry -> now - entry.getValue() > TTL_MILLIS);
    }
}
