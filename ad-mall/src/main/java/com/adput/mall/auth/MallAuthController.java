package com.adput.mall.auth;

import com.adput.common.api.ApiResult;
import com.adput.mall.auth.dto.MallLoginRequest;
import com.adput.mall.auth.dto.MallLoginResponse;
import com.adput.mall.auth.dto.MallRegisterRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 电商站登录与当前登录态。 */
@RestController
@RequestMapping("/api/mall")
public class MallAuthController {

    private final MallAuthService mallAuthService;

    public MallAuthController(MallAuthService mallAuthService) {
        this.mallAuthService = mallAuthService;
    }

    @PostMapping("/login")
    public ApiResult<MallLoginResponse> login(@RequestBody MallLoginRequest request) {
        MallLoginResponse response = mallAuthService.login(request.username(), request.password(), request.userType());
        return ApiResult.ok(response);
    }

    /** 注册商家 / 消费者账号，成功后直接返回登录态（与登录同结构）。 */
    @PostMapping("/register")
    public ApiResult<MallLoginResponse> register(@RequestBody MallRegisterRequest request) {
        MallLoginResponse response = mallAuthService.register(
                request.username(), request.password(), request.userType(),
                request.shopName(), request.nickname());
        return ApiResult.ok(response);
    }

    @GetMapping("/me")
    public ApiResult<MallLoginUser> me(HttpServletRequest request) {
        return ApiResult.ok((MallLoginUser) request.getAttribute(MallAuthInterceptor.ATTR_LOGIN_USER));
    }
}

