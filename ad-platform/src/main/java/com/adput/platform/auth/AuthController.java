package com.adput.platform.auth;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.dto.LoginRequest;
import com.adput.common.dto.LoginResponse;
import com.adput.common.exception.BizException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/** 平台账号登录与当前用户。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(SysUserMapper sysUserMapper, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ApiResult<LoginResponse> login(@RequestBody LoginRequest request) {
        if (request == null || isBlank(request.username()) || isBlank(request.password())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "用户名与密码不能为空");
        }
        SysUser user = sysUserMapper.selectByUsername(request.username().trim());
        if (user == null || user.getStatus() == null || user.getStatus() == 0
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.SIGN_INVALID, "用户名或密码错误");
        }
        sysUserMapper.updateLastLogin(user.getId(), LocalDateTime.now());
        LoginUser loginUser = new LoginUser(user.getId(), user.getMemberId(), user.getRole(), user.getUsername());
        return ApiResult.ok(new LoginResponse(jwtService.sign(loginUser), user.getRole(), user.getMemberId(), user.getUsername()));
    }

    @GetMapping("/me")
    public ApiResult<LoginUser> me(HttpServletRequest request) {
        return ApiResult.ok((LoginUser) request.getAttribute(AuthInterceptor.ATTR_LOGIN_USER));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
