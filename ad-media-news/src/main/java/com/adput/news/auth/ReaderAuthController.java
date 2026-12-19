package com.adput.news.auth;

import com.adput.common.api.ApiResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 读者登录。 */
@RestController
@RequestMapping("/api/reader")
public class ReaderAuthController {

    private final ReaderAuthService readerAuthService;

    public ReaderAuthController(ReaderAuthService readerAuthService) {
        this.readerAuthService = readerAuthService;
    }

    @PostMapping("/login")
    public ApiResult<ReaderAuthService.LoginResult> login(@RequestBody LoginRequest request) {
        return ApiResult.ok(readerAuthService.login(request.username(), request.password()));
    }

    /** 读者注册：成功后直接返回登录态（与登录同结构）。 */
    @PostMapping("/register")
    public ApiResult<ReaderAuthService.LoginResult> register(@RequestBody RegisterRequest request) {
        return ApiResult.ok(readerAuthService.register(request.username(), request.password(), request.nickname()));
    }

    /** 登录请求。 */
    public record LoginRequest(String username, String password) {
    }

    /** 注册请求。 */
    public record RegisterRequest(String username, String password, String nickname) {
    }

    /** 密码编码器（只用来校验 BCrypt，不引入完整 Spring Security）。 */
    @Configuration
    public static class PasswordConfig {

        @Bean
        public PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }
}
