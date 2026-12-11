package com.adput.mall.auth;

import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.adput.mall.support.ErrorWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Arrays;
import java.util.stream.Collectors;

/** /api/mall/** 的登录态与用户类型校验。 */
@Component
public class MallAuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_LOGIN_USER = "adput.mall.loginUser";
    private static final String BEARER = "Bearer ";

    private final MallJwtService mallJwtService;
    private final ErrorWriter errorWriter;

    public MallAuthInterceptor(MallJwtService mallJwtService, ErrorWriter errorWriter) {
        this.mallJwtService = mallJwtService;
        this.errorWriter = errorWriter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        MallLoginUser loginUser;
        try {
            String header = request.getHeader("Authorization");
            if (header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
                throw new BizException(ErrorCode.SIGN_INVALID, "缺少 Authorization: Bearer token");
            }
            loginUser = mallJwtService.parse(header.substring(BEARER.length()).trim());
        } catch (BizException e) {
            errorWriter.write(response, e.errorCode(), e.getMessage());
            return false;
        }
        request.setAttribute(ATTR_LOGIN_USER, loginUser);

        RequireUserType required = resolve(handler);
        if (required != null && Arrays.stream(required.value()).noneMatch(t -> t == loginUser.userType())) {
            String needed = Arrays.stream(required.value()).map(Enum::name).collect(Collectors.joining("/"));
            errorWriter.write(response, ErrorCode.NO_PERMISSION, "需要用户类型：" + needed);
            return false;
        }
        return true;
    }

    private RequireUserType resolve(Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return null;
        }
        RequireUserType onMethod = handlerMethod.getMethodAnnotation(RequireUserType.class);
        return onMethod != null ? onMethod : handlerMethod.getBeanType().getAnnotation(RequireUserType.class);
    }
}
