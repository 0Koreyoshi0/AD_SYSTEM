package com.adput.platform.billing;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.AdEventBatchRequest;
import com.adput.common.dto.AdEventBatchResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-10：媒体站批量上报曝光/点击（签名由拦截器校验）。 */
@RestController
@RequestMapping("/openapi/ad/event")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/batch")
    public ApiResult<AdEventBatchResult> batch(@RequestHeader("X-Site-Code") String headerSiteCode,
                                               @RequestBody AdEventBatchRequest request) {
        // 以签名头为准：body 里的 siteCode 可被伪造，不能作为计费归属依据
        return ApiResult.ok(eventService.ingest(headerSiteCode, request.events()));
    }
}
