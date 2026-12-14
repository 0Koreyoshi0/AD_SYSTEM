package com.adput.platform.admin;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.Role;
import com.adput.common.dto.AdOfflineRequest;
import com.adput.common.dto.AdSubmitResult;
import com.adput.common.dto.InterestUpsertRequest;
import com.adput.common.dto.InterestView;
import com.adput.common.dto.PageView;
import com.adput.platform.ad.AdService;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.audit.AuditService;
import com.adput.platform.auth.AuthInterceptor;
import com.adput.platform.auth.LoginUser;
import com.adput.platform.auth.RequireRole;
import com.adput.platform.interest.InterestService;
import com.adput.platform.report.StatService;
import jakarta.servlet.http.HttpServletRequest;

import java.time.LocalDate;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端页面专用的 JWT 通道（`/api/admin/**`，仅 ADMIN）。
 *
 * <p>为什么不让浏览器直接调 `/openapi/**`：跨站接口要求 HMAC 签名，密钥一旦进浏览器就等于对全网公开。
 * 因此页面走 JWT，控制器只做参数适配，业务仍复用 {@code AdService} / {@code AuditService} / {@code InterestService}，
 * 与站点间调用的行为完全一致。
 */
@RestController
@RequestMapping("/api/admin")
@RequireRole(Role.ADMIN)
public class AdminController {

    private final AdService adService;
    private final AuditService auditService;
    private final InterestService interestService;
    private final StatService statService;

    public AdminController(AdService adService, AuditService auditService, InterestService interestService,
                           StatService statService) {
        this.adService = adService;
        this.auditService = auditService;
        this.interestService = interestService;
        this.statService = statService;
    }

    /**
     * 手动触发日结（幂等可重跑）：媒体收益读的是 settlement_daily，
     * 而定时任务只在每天 00:05 结算「昨天」，测试与演示当天看不到收益，故提供手动入口。
     */
    @PostMapping("/stat/settle")
    public ApiResult<Map<String, Object>> settle(@RequestParam(required = false) String date) {
        LocalDate statDate = (date == null || date.isBlank()) ? LocalDate.now().minusDays(1) : LocalDate.parse(date);
        int ads = statService.runFor(statDate);
        return ApiResult.ok(Map.of("statDate", statDate.toString(), "ads", ads));
    }

    @GetMapping("/ad/page")
    public ApiResult<PageView<Ad>> adPage(@RequestParam(required = false) String status,
                                         @RequestParam(required = false) Long memberId,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(adService.page(status, memberId, page, size));
    }

    @PostMapping("/ad/audit")
    public ApiResult<AuditService.AuditResult> audit(@RequestBody AdminAuditRequest request,
                                                    HttpServletRequest servletRequest) {
        LoginUser operator = currentUser(servletRequest);
        return ApiResult.ok(auditService.audit(request.adId(), Boolean.TRUE.equals(request.pass()),
                request.reason(), operator.memberId()));
    }

    @PostMapping("/ad/offline")
    public ApiResult<AdSubmitResult> offline(@RequestBody AdOfflineRequest request,
                                             HttpServletRequest servletRequest) {
        LoginUser operator = currentUser(servletRequest);
        String status = adService.offline(request.adId(), operator.memberId());
        return ApiResult.ok(new AdSubmitResult(request.adId(), status));
    }

    @GetMapping("/interest/{uid}")
    public ApiResult<InterestView> interest(@PathVariable String uid) {
        return ApiResult.ok(interestService.tagsOf(uid));
    }

    @PutMapping("/interest/{uid}")
    public ApiResult<InterestView> maintainInterest(@PathVariable String uid,
                                                    @RequestBody InterestUpsertRequest request) {
        return ApiResult.ok(interestService.maintain(uid, request));
    }

    private LoginUser currentUser(HttpServletRequest request) {
        return (LoginUser) request.getAttribute(AuthInterceptor.ATTR_LOGIN_USER);
    }

    /** 审核请求体：auditorId 由网关（拦截器）注入，前端不传。 */
    public record AdminAuditRequest(long adId, Boolean pass, String reason) {
    }
}
