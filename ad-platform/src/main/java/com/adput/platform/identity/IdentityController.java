package com.adput.platform.identity;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.dto.IdentityIssueRequest;
import com.adput.common.dto.IdentityIssueResponse;
import com.adput.common.dto.IdentityMergeRequest;
import com.adput.common.dto.IdentityVerifyRequest;
import com.adput.common.dto.IdentityVerifyResponse;
import com.adput.common.exception.BizException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-01 / API-02：跨站身份签发与校验。 */
@RestController
@RequestMapping("/openapi/identity")
public class IdentityController {

    private final IdentityService identityService;

    public IdentityController(IdentityService identityService) {
        this.identityService = identityService;
    }

    @PostMapping("/issue")
    public ApiResult<IdentityIssueResponse> issue(@RequestBody IdentityIssueRequest request) {
        if (request == null || isBlank(request.siteCode()) || isBlank(request.localUserId())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "siteCode 与 localUserId 不能为空");
        }
        return ApiResult.ok(identityService.issue(request.siteCode(), request.localUserId(), request.localUserName()));
    }

    @PostMapping("/verify")
    public ApiResult<IdentityVerifyResponse> verify(@RequestBody IdentityVerifyRequest request) {
        if (request == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请求体不能为空");
        }
        return ApiResult.ok(identityService.verify(request.uid()));
    }

    /**
     * API-03 跨站账号绑定：把媒体站旧 UID 的画像合并进电商 UID。
     * 只合并兴趣标签（同标签权重取大），不动行为日志与档案。
     */
    @PostMapping("/merge")
    public ApiResult<IdentityMergeResponse> merge(@RequestBody IdentityMergeRequest request) {
        if (request == null || isBlank(request.fromUid()) || isBlank(request.toUid())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "fromUid 与 toUid 不能为空");
        }
        return ApiResult.ok(identityService.merge(request.fromUid().trim(), request.toUid().trim()));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
