package com.adput.platform.interest;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.BehaviorReportRequest;
import com.adput.common.dto.BehaviorReportResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-03：站点上报行为（HMAC 签名）。 */
@RestController
@RequestMapping("/openapi/behavior")
public class BehaviorController {

    private final InterestService interestService;

    public BehaviorController(InterestService interestService) {
        this.interestService = interestService;
    }

    @PostMapping("/browse")
    public ApiResult<BehaviorReportResult> browse(@RequestBody BehaviorReportRequest request) {
        return ApiResult.ok(interestService.applyBehavior(request));
    }
}
