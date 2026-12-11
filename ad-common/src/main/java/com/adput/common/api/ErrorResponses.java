package com.adput.common.api;

/**
 * 业务错误码 → HTTP 状态码（纯整数，不依赖 Spring，方便各站点复用）。
 */
public final class ErrorResponses {

    private ErrorResponses() {
    }

    public static int statusOf(ErrorCode code) {
        return switch (code) {
            case PARAM_INVALID, BIZ_RULE -> 400;
            case SIGN_INVALID, TICKET_EXPIRED, SITE_SECRET_INVALID, SITE_DISABLED -> 401;
            case NO_PERMISSION -> 403;
            case NOT_FOUND -> 404;
            case STATE_CONFLICT -> 409;
            case RATE_LIMITED -> 429;
            case NO_AD -> 503;
            case DEPENDENCY_UNAVAILABLE -> 502;
            default -> 500;
        };
    }
}
