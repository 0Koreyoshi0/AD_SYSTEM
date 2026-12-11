package com.adput.platform.identity;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.sign.SignUtil;
import com.adput.platform.identity.model.Member;
import com.adput.platform.support.ErrorResponses;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * /openapi/** 统一签名校验（方案 §4.1.2）。顺序：头完整性 → 站点有效性 → 时间窗 → 验签 → nonce。
 */
@Component
public class SignatureInterceptor implements HandlerInterceptor {

    public static final String ATTR_SITE_CODE = "adput.siteCode";
    public static final String HEADER_SITE_CODE = "X-Site-Code";
    public static final String HEADER_TS = "X-Ts";
    public static final String HEADER_NONCE = "X-Nonce";
    public static final String HEADER_SIGN = "X-Sign";
    public static final String HEADER_UID = "X-Uid";

    private final SiteAuthService siteAuthService;
    private final NonceService nonceService;
    private final ObjectMapper objectMapper;

    public SignatureInterceptor(SiteAuthService siteAuthService, NonceService nonceService, ObjectMapper objectMapper) {
        this.siteAuthService = siteAuthService;
        this.nonceService = nonceService;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String siteCode = request.getHeader(HEADER_SITE_CODE);
        String tsHeader = request.getHeader(HEADER_TS);
        String nonce = request.getHeader(HEADER_NONCE);
        String sign = request.getHeader(HEADER_SIGN);
        String uid = request.getHeader(HEADER_UID);

        if (isBlank(siteCode) || isBlank(tsHeader) || isBlank(nonce) || isBlank(sign)) {
            return reject(response, ErrorCode.SIGN_INVALID, "缺少签名头 X-Site-Code/X-Ts/X-Nonce/X-Sign");
        }

        long ts;
        try {
            ts = Long.parseLong(tsHeader.trim());
        } catch (NumberFormatException e) {
            return reject(response, ErrorCode.SIGN_INVALID, "X-Ts 不是合法毫秒时间戳");
        }

        Member member = siteAuthService.findBySiteCode(siteCode);
        if (member == null) {
            return reject(response, ErrorCode.SITE_SECRET_INVALID, "站点未登记：" + siteCode);
        }
        if (member.getStatus() != null && member.getStatus() == 0) {
            return reject(response, ErrorCode.SITE_DISABLED, "站点已禁用：" + siteCode);
        }
        if (!SignUtil.withinWindow(ts, System.currentTimeMillis())) {
            return reject(response, ErrorCode.TICKET_EXPIRED, "请求时间戳超出 ±5 分钟窗口");
        }
        if (!SignUtil.verify(member.getAppSecret(), siteCode, uid == null ? "" : uid, ts, nonce, sign)) {
            return reject(response, ErrorCode.SIGN_INVALID, "签名校验失败");
        }
        if (!nonceService.register(siteCode, nonce, ts)) {
            return reject(response, ErrorCode.RATE_LIMITED, "nonce 重复，疑似重放");
        }

        request.setAttribute(ATTR_SITE_CODE, siteCode);
        return true;
    }

    private boolean reject(HttpServletResponse response, ErrorCode code, String message) throws IOException {
        HttpStatus status = ErrorResponses.statusOf(code);
        response.setStatus(status.value());
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        ApiResult<Void> body = ApiResult.fail(code, message);
        response.getWriter().write(objectMapper.writeValueAsString(body));
        response.getWriter().flush();
        return false;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
