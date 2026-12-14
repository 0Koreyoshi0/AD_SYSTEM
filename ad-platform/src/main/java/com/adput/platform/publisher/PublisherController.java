package com.adput.platform.publisher;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.Role;
import com.adput.platform.auth.AuthInterceptor;
import com.adput.platform.auth.LoginUser;
import com.adput.platform.auth.RequireRole;
import com.adput.platform.report.StatViews;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 媒体工作台（v1.1 §4.2 API-PB1~PB4，JWT 通道，仅 PUBLISHER）。
 *
 * <p>媒体只有库存开关、计量数据、结算单三件事；点位范围由 {@code media_site.member_id} 限定。</p>
 */
@RestController
@RequestMapping("/api/publisher")
@RequireRole(Role.PUBLISHER)
public class PublisherController {

    private final PublisherService publisherService;

    public PublisherController(PublisherService publisherService) {
        this.publisherService = publisherService;
    }

    /** API-PB1：我的广告位。 */
    @GetMapping("/slots")
    public ApiResult<List<PublisherView.SlotItem>> slots(HttpServletRequest request) {
        return ApiResult.ok(publisherService.slots(currentUser(request)));
    }

    /** API-PB2：启停广告位。 */
    @PutMapping("/slots/{slotCode}/status")
    public ApiResult<PublisherView.SlotItem> setStatus(@PathVariable String slotCode,
                                                       @RequestBody StatusRequest body,
                                                       HttpServletRequest request) {
        return ApiResult.ok(publisherService.setStatus(slotCode, body.status(), currentUser(request)));
    }

    /** API-PB3：分位分日数据。 */
    @GetMapping("/stat")
    public ApiResult<PublisherView.StatView> stat(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletRequest request) {
        return ApiResult.ok(publisherService.stat(from, to, currentUser(request)));
    }

    /** API-PB4：结算单。 */
    @GetMapping("/settlement")
    public ApiResult<StatViews.SettlementView> settlement(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletRequest request) {
        return ApiResult.ok(publisherService.settlement(from, to, currentUser(request)));
    }

    private LoginUser currentUser(HttpServletRequest request) {
        return (LoginUser) request.getAttribute(AuthInterceptor.ATTR_LOGIN_USER);
    }

    /** 启停请求体。 */
    public record StatusRequest(int status) {
    }
}
