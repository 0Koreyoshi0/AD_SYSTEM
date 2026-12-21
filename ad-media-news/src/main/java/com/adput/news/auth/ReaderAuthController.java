package com.adput.news.auth;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.adput.common.jwt.JwtCodec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.RequestHeader;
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
    private final String jwtSecret;

    public ReaderAuthController(ReaderAuthService readerAuthService,
                                @Value("${adput.news.jwt-secret}") String jwtSecret) {
        this.readerAuthService = readerAuthService;
        this.jwtSecret = jwtSecret;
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

    /**
     * 绑定电商账号：登录电商后，把当前读者账号的推荐 UID 换成电商 UID。
     * 需要读者登录态（Authorization: Bearer）。
     */
    @PostMapping("/bind")
    public ApiResult<Void> bind(@RequestHeader(value = "Authorization", required = false) String authorization,
                                @RequestBody BindRequest request) {
        long readerId = readerIdOf(authorization);
        readerAuthService.bind(readerId, request == null ? null : request.uid());
        return ApiResult.ok(null);
    }

    private long readerIdOf(String authorization) {
        String prefix = "Bearer ";
        if (authorization == null || !authorization.regionMatches(true, 0, prefix, 0, prefix.length())) {
            throw new BizException(ErrorCode.SIGN_INVALID, "缺少 Authorization: Bearer token");
        }
        var claims = JwtCodec.decode(authorization.substring(prefix.length()).trim(), jwtSecret);
        return JwtCodec.asLong(claims.get("sub"));
    }

    /** 绑定请求体：电商账号的全局 UID。 */
    public record BindRequest(String uid) {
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
