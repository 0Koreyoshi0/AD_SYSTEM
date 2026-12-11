package com.adput.news.ad;

import com.adput.common.api.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 广告位渲染接口。契约要求：**任何异常都返回 code=0**，页面不能因为广告挂掉而白屏。
 */
@RestController
@RequestMapping("/api/slot")
public class SlotController {

    private final SlotService slotService;

    public SlotController(SlotService slotService) {
        this.slotService = slotService;
    }

    @GetMapping("/{slotCode}/ads")
    public ApiResult<SlotAdsView> ads(@PathVariable String slotCode,
                                      @RequestParam(required = false) String uid) {
        return ApiResult.ok(slotService.ads(slotCode, uid));
    }
}
