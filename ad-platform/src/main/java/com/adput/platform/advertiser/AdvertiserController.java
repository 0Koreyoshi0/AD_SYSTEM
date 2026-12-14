package com.adput.platform.advertiser;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.Role;
import com.adput.common.dto.AdSubmitRequest;
import com.adput.common.dto.AdSubmitResult;
import com.adput.common.dto.AdTarget;
import com.adput.common.dto.PageView;
import com.adput.platform.auth.AuthInterceptor;
import com.adput.platform.auth.LoginUser;
import com.adput.platform.auth.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 广告主工作台（v1.1 §4.2 API-PA1~PA5，JWT 通道，仅 ADVERTISER）。
 *
 * <p>浏览器永远拿不到站点密钥，所以广告主自助配置一律走 JWT；
 * 作用范围强制取 JWT 的 memberId，前端传什么 advertiserId 都不作数。</p>
 */
@RestController
@RequestMapping("/api/advertiser")
@RequireRole(Role.ADVERTISER)
public class AdvertiserController {

    private final AdvertiserService advertiserService;

    public AdvertiserController(AdvertiserService advertiserService) {
        this.advertiserService = advertiserService;
    }

    /** 可选广告位目录（投放配置页按站点分组展示，只列开放中的位）。 */
    @GetMapping("/slots")
    public ApiResult<List<SlotOption>> slots() {
        return ApiResult.ok(advertiserService.slotCatalog());
    }

    /** API-PA1：我的广告列表。 */
    @GetMapping("/ad/page")
    public ApiResult<PageView<AdvertiserView.AdItem>> page(@RequestParam(required = false) String status,
                                                           @RequestParam(defaultValue = "1") int page,
                                                           @RequestParam(defaultValue = "10") int size,
                                                           HttpServletRequest request) {
        return ApiResult.ok(advertiserService.page(status, page, size, currentUser(request)));
    }

    /** API-PA2：设置投放应答规则。 */
    @PutMapping("/ad/{adId}/placement")
    public ApiResult<Void> setPlacement(@PathVariable long adId, @RequestBody PlacementRequest body,
                                        HttpServletRequest request) {
        advertiserService.setPlacement(adId, body == null ? List.of() : body.slotCodes(),
                body == null ? null : body.target(), currentUser(request));
        return ApiResult.ok(null);
    }

    /** API-PA3：下线自己的广告。 */
    @PostMapping("/ad/offline")
    public ApiResult<AdSubmitResult> offline(@RequestBody OfflineRequest body, HttpServletRequest request) {
        LoginUser user = currentUser(request);
        String status = advertiserService.offline(body.adId(), user);
        return ApiResult.ok(new AdSubmitResult(body.adId(), status));
    }

    /** API-PA4：分站点效果。 */
    @GetMapping("/stat")
    public ApiResult<AdvertiserView.StatView> stat(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletRequest request) {
        return ApiResult.ok(advertiserService.stat(from, to, currentUser(request)));
    }

    /** API-PA5：改被驳回广告的内容并重投。 */
    @PutMapping("/ad/{adId}")
    public ApiResult<AdSubmitResult> resubmit(@PathVariable long adId, @RequestBody AdSubmitRequest body,
                                              HttpServletRequest request) {
        AdSubmitRequest withId = new AdSubmitRequest(body.memberId(), body.advertiserId(), body.title(),
                body.description(), body.creativeType(), body.creativeUrl(), body.landingUrl(),
                body.billingType(), body.bidPrice(), body.budgetTotal(), body.scheduleStart(),
                body.scheduleEnd(), body.target(), adId);
        return ApiResult.ok(advertiserService.resubmit(withId, currentUser(request)));
    }

    private LoginUser currentUser(HttpServletRequest request) {
        return (LoginUser) request.getAttribute(AuthInterceptor.ATTR_LOGIN_USER);
    }

    /** 投放应答规则请求体：位置白名单 + 人群定向（target 为空表示不改定向）。 */
    public record PlacementRequest(List<String> slotCodes, AdTarget target) {
    }

    /** 下线请求体。 */
    public record OfflineRequest(long adId) {
    }

    /** 广告位选项：slotCode + 所属站点 + 容量 + 状态。 */
    public record SlotOption(String slotCode, String slotName, String siteCode, int capacity, int status) {
    }
}
