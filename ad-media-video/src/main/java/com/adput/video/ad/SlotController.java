package com.adput.video.ad;

import com.adput.common.api.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 广告位接口（与新闻站同契约：任何情况都 code=0）。 */
@RestController
@RequestMapping("/api/slot")
public class SlotController {

    private final VideoSlotService videoSlotService;

    public SlotController(VideoSlotService videoSlotService) {
        this.videoSlotService = videoSlotService;
    }

    @GetMapping("/{slotCode}/ads")
    public ApiResult<SlotAdsView> ads(@PathVariable String slotCode,
                                      @RequestParam(required = false) String uid) {
        return ApiResult.ok(videoSlotService.ads(slotCode, uid));
    }
}
