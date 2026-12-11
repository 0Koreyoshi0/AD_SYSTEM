package com.adput.platform.auth;

import com.adput.common.api.ErrorCode;
import com.adput.common.constant.Role;
import com.adput.common.exception.BizException;
import com.adput.platform.support.ErrorWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * /api/** 的登录态与角色校验：解析 Bearer JWT，写入 LoginUser，再按 {@link RequireRole} 判权。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_LOGIN_USER = "adput.loginUser";
    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;
    private final ErrorWriter errorWriter;

    public AuthInterceptor(JwtService jwtService, ErrorWriter errorWriter) {
        this.jwtService = jwtService;
        this.errorWriter = errorWriter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        LoginUser loginUser;
        try {
            String header = request.getHeader("Authorization");
            if (header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
                throw new BizException(ErrorCode.SIGN_INVALID, "缺少 Authorization: Bearer token");
            }
            loginUser = jwtService.parse(header.substring(BEARER.length()).trim());
        } catch (BizException e) {
            errorWriter.write(response, e.errorCode(), e.getMessage());
            return false;
        }
        request.setAttribute(ATTR_LOGIN_USER, loginUser);

        RequireRole requireRole = resolveRequireRole(handler);
        if (requireRole != null && !hasAnyRole(loginUser, requireRole)) {
            String needed = Arrays.stream(requireRole.value()).map(Enum::name).collect(Collectors.joining("/"));
            errorWriter.write(response, ErrorCode.NO_PERMISSION, "需要角色：" + needed);
            return false;
        }
        return true;
    }

    private boolean hasAnyRole(LoginUser loginUser, RequireRole requireRole) {
        return Arrays.stream(requireRole.value()).anyMatch(role -> role.name().equalsIgnoreCase(loginUser.role()));
    }

    private RequireRole resolveRequireRole(Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return null;
        }
        RequireRole onMethod = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (onMethod != null) {
            return onMethod;
        }
        return handlerMethod.getBeanType().getAnnotation(RequireRole.class);
    }
}
