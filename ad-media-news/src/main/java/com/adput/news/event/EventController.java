package com.adput.news.event;

import com.adput.common.api.ApiResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/** 曝光上报：落本地 + 立刻尝试上送（失败也不报错，后台会重试）。 */
@RestController
@RequestMapping("/api/event")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/impression")
    public ApiResult<Map<String, Object>> impression(@RequestBody ImpressionRequest request) {
        boolean enqueued = eventService.enqueue(request.adId(), "IMPRESSION", request.eventId(),
                request.occurredAt());
        boolean synced = enqueued && eventService.flush();
        return ApiResult.ok(Map.of("accepted", enqueued, "synced", synced));
    }

    /** 曝光上报请求体。 */
    public record ImpressionRequest(Long adId, String requestId, String eventId, LocalDateTime occurredAt) {
    }
}
