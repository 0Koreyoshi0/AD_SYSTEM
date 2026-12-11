package com.adput.video.event;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.SiteCode;
import com.adput.common.dto.AdEventBatchRequest;
import com.adput.common.dto.AdEventBatchResult;
import com.adput.common.dto.AdEventItem;
import com.adput.common.sign.SignUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 视频站事件上报（与新闻站同构、独立实现）：先落本地再攒批上送。
 */
@Service
public class VideoEventService {

    private static final Logger log = LoggerFactory.getLogger(VideoEventService.class);
    private static final int BATCH_SIZE = 50;
    private static final int TIMEOUT_MS = 2000;

    private final LocalEventMapper localEventMapper;
    private final RestClient restClient;
    private final String secret;

    public VideoEventService(LocalEventMapper localEventMapper, RestClient.Builder builder,
                             @Value("${adput.video.platform-base-url}") String baseUrl,
                             @Value("${adput.video.secret}") String secret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(TIMEOUT_MS);
        this.localEventMapper = localEventMapper;
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory).build();
        this.secret = secret;
    }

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

    public boolean flush() {
        List<LocalEvent> pending = localEventMapper.selectUnsynced(BATCH_SIZE);
        if (pending.isEmpty()) {
            return true;
        }
        try {
            send(pending);
            for (LocalEvent event : pending) {
                localEventMapper.markSynced(event.getId());
            }
            return true;
        } catch (RuntimeException e) {
            log.warn("视频站事件上报失败，保留待重试：{} 条，cause={}", pending.size(), e.toString());
            return false;
        }
    }

    private void send(List<LocalEvent> events) {
        List<AdEventItem> items = events.stream()
                .map(event -> new AdEventItem(event.getEventId(), event.getAdId(), 0L, null,
                        event.getEventType(), null, null, event.getOccurredAt()))
                .collect(Collectors.toList());
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        ApiResult<AdEventBatchResult> response = restClient.post()
                .uri("/openapi/ad/event/batch")
                .header("X-Site-Code", SiteCode.VIDEO)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, SiteCode.VIDEO, "", ts, nonce))
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AdEventBatchRequest(SiteCode.VIDEO, items))
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResult<AdEventBatchResult>>() {
                });
        if (response == null) {
            throw new IllegalStateException("平台事件接口返回空");
        }
    }

    @Scheduled(fixedDelayString = "${adput.video.flush-delay-millis:500}")
    public void scheduledFlush() {
        flush();
    }
}
