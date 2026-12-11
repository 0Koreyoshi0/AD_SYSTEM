package com.adput.video.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** 贴片点击中转：先记 CLICK 再 302。 */
@RestController
@RequestMapping("/ad")
public class ClickController {

    private static final Logger log = LoggerFactory.getLogger(ClickController.class);

    private final VideoEventService eventService;
    private final String siteHome;

    public ClickController(VideoEventService eventService,
                           @Value("${adput.video.site-home:http://127.0.0.1:8083}") String siteHome) {
        this.eventService = eventService;
        this.siteHome = siteHome;
    }

    @GetMapping("/click")
    public ResponseEntity<Void> click(@RequestParam(name = "ad", required = false) Long adId,
                                      @RequestParam(name = "req", required = false) String requestId,
                                      @RequestParam(name = "target", required = false) String target) {
        try {
            if (adId != null && adId > 0) {
                eventService.enqueue(adId, "CLICK", null, null);
                eventService.flush();
            }
        } catch (RuntimeException e) {
            log.warn("贴片点击上报失败，仍然跳转：ad={}, cause={}", adId, e.toString());
        }
        String location = target == null || target.isBlank() ? siteHome : target;
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, URI.create(location).toString()).build();
    }
}
