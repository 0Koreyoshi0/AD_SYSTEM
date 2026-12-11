package com.adput.platform.ad;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.SlotRegisterRequest;
import com.adput.common.dto.SlotRegisterResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-08：媒体站注册广告位。 */
@RestController
@RequestMapping("/openapi/slot")
public class AdSlotController {

    private final AdSlotService adSlotService;

    public AdSlotController(AdSlotService adSlotService) {
        this.adSlotService = adSlotService;
    }

    @PostMapping("/register")
    public ApiResult<SlotRegisterResponse> register(@RequestBody SlotRegisterRequest request) {
        return ApiResult.ok(adSlotService.register(request));
    }
}
