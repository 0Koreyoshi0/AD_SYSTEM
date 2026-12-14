package com.adput.platform.interest;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.BehaviorReportRequest;
import com.adput.common.dto.BehaviorReportResult;
import com.adput.platform.ad.AdSlotAssignmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API-03：站点上报行为（HMAC 签名）。
 *
 * <p>画像一旦更新，就清掉该用户的广告位绑定，让「最近兴趣」在下一次广告请求立即生效，
 * 而不是干等 30 分钟 TTL —— 这是「浏览新品类后广告跟着变」的关键一步。</p>
 */
@RestController
@RequestMapping("/openapi/behavior")
public class BehaviorController {

    private static final Logger log = LoggerFactory.getLogger(BehaviorController.class);

    private final InterestService interestService;
    private final AdSlotAssignmentService assignmentService;

    public BehaviorController(InterestService interestService, AdSlotAssignmentService assignmentService) {
        this.interestService = interestService;
        this.assignmentService = assignmentService;
    }

    @PostMapping("/browse")
    public ApiResult<BehaviorReportResult> browse(@RequestBody BehaviorReportRequest request) {
        BehaviorReportResult result = interestService.applyBehavior(request);
        try {
            if (request != null && request.uid() != null && !request.uid().isBlank()) {
                assignmentService.releaseByUid(request.uid());
            }
        } catch (RuntimeException e) {
            // 清理绑定失败不能影响行为上报本身（画像已经写成功）
            log.warn("行为上报后清理广告位绑定失败：uid={} {}", request.uid(), e.toString());
        }
        return ApiResult.ok(result);
    }
}