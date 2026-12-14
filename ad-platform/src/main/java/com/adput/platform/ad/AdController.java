package com.adput.platform.ad;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.AdOfflineRequest;
import com.adput.common.dto.AdSubmitRequest;
import com.adput.common.dto.AdSubmitResult;
import com.adput.common.dto.PageView;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.identity.SignatureInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API-06/15/16：广告提交、查询、下线。 */
@RestController
@RequestMapping("/openapi/ad")
public class AdController {

    private final AdService adService;
    private final AdOwnerResolver adOwnerResolver;

    public AdController(AdService adService, AdOwnerResolver adOwnerResolver) {
        this.adService = adService;
        this.adOwnerResolver = adOwnerResolver;
    }

    @PostMapping("/submit")
    public ApiResult<AdSubmitResult> submit(HttpServletRequest httpRequest, @RequestBody AdSubmitRequest request) {
        String siteCode = (String) httpRequest.getAttribute(SignatureInterceptor.ATTR_SITE_CODE);
        AdOwner owner = adOwnerResolver.resolve(siteCode);
        return ApiResult.ok(adService.submit(request, owner));
    }

    /** 未传 memberId 时按站点自身会员收口，站点无需（也不应）自己猜会员 ID。 */
    @GetMapping("/page")
    public ApiResult<PageView<Ad>> page(HttpServletRequest httpRequest,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) Long memberId,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "10") int size) {
        Long scope = memberId;
        if (scope == null) {
            String siteCode = (String) httpRequest.getAttribute(SignatureInterceptor.ATTR_SITE_CODE);
            scope = adOwnerResolver.resolve(siteCode).memberId();
        }
        return ApiResult.ok(adService.page(status, scope, page, size));
    }

    @PostMapping("/offline")
    public ApiResult<AdSubmitResult> offline(@RequestBody AdOfflineRequest request) {
        String status = adService.offline(request.adId(), request.operatorId());
        return ApiResult.ok(new AdSubmitResult(request.adId(), status));
    }
}
