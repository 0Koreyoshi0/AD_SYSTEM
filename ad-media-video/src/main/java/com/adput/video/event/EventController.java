package com.adput.video.event;

import com.adput.common.api.ApiResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/** 贴片曝光上报。 */
@RestController
@RequestMapping("/api/event")
public class EventController {

    private final VideoEventService eventService;

    public EventController(VideoEventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/impression")
    public ApiResult<Map<String, Object>> impression(@RequestBody ImpressionRequest request) {
        boolean accepted = eventService.enqueue(request.adId(), "IMPRESSION", request.eventId(),
                request.occurredAt());
        boolean synced = accepted && eventService.flush();
        return ApiResult.ok(Map.of("accepted", accepted, "synced", synced));
    }

    /** 曝光上报请求体。 */
    public record ImpressionRequest(Long adId, String requestId, String eventId, LocalDateTime occurredAt) {
    }
}
