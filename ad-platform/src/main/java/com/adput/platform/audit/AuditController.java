package com.adput.platform.audit;

import com.adput.common.api.ApiResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-07：广告审核。 */
@RestController
@RequestMapping("/openapi/ad")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @PostMapping("/audit")
    public ApiResult<AuditService.AuditResult> audit(@RequestBody AuditRequest request) {
        return ApiResult.ok(auditService.audit(request.adId(), Boolean.TRUE.equals(request.pass()),
                request.reason(), request.auditorId()));
    }

    /** 审核请求体。 */
    public record AuditRequest(long adId, Boolean pass, String reason, Long auditorId) {
    }
}
