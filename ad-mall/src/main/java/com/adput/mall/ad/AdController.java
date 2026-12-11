package com.adput.mall.ad;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.UserType;
import com.adput.common.dto.AdSubmitRequest;
import com.adput.mall.auth.MallAuthInterceptor;
import com.adput.mall.auth.MallLoginUser;
import com.adput.mall.auth.RequireUserType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 商家投放入口（/api/mall/ad）。 */
@RestController
@RequestMapping("/api/mall/ad")
@RequireUserType(UserType.MERCHANT)
public class AdController {

    private final MallAdService mallAdService;

    public AdController(MallAdService mallAdService) {
        this.mallAdService = mallAdService;
    }

    @PostMapping
    public ApiResult<MallAdService.MallAdView> create(HttpServletRequest request, @RequestBody AdSubmitRequest body) {
        MallLoginUser loginUser = (MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER);
        return ApiResult.ok(mallAdService.create(loginUser, body));
    }

    @GetMapping
    public ApiResult<List<MallAdService.MallAdView>> list(HttpServletRequest request) {
        MallLoginUser loginUser = (MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER);
        return ApiResult.ok(mallAdService.list(loginUser));
    }
}
