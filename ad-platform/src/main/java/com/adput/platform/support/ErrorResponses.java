package com.adput.platform.support;

import com.adput.common.api.ErrorCode;
import org.springframework.http.HttpStatus;

/** 业务错误码 → HTTP 状态码。跨站调用方既看 HTTP 状态，也看响应体 code。 */
public final class ErrorResponses {

    private ErrorResponses() {
    }

    public static HttpStatus statusOf(ErrorCode code) {
        return switch (code) {
            case PARAM_INVALID, BIZ_RULE -> HttpStatus.BAD_REQUEST;
            case SIGN_INVALID, TICKET_EXPIRED, SITE_SECRET_INVALID, SITE_DISABLED -> HttpStatus.UNAUTHORIZED;
            case NO_PERMISSION -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case STATE_CONFLICT -> HttpStatus.CONFLICT;
            case RATE_LIMITED -> HttpStatus.TOO_MANY_REQUESTS;
            case NO_AD -> HttpStatus.SERVICE_UNAVAILABLE;
            case DEPENDENCY_UNAVAILABLE -> HttpStatus.BAD_GATEWAY;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }
}
