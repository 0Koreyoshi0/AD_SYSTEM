package com.adput.common.api;

/**
 * 统一响应体。code=0 表示成功，其余见 {@link ErrorCode}。
 *
 * @param code    业务错误码
 * @param msg     提示消息
 * @param data    业务数据
 * @param traceId 链路追踪号（跨站调用透传，便于排障）
 */
public record ApiResult<T>(int code, String msg, T data, String traceId) {

    public static <T> ApiResult<T> ok(T data) {
        return new ApiResult<>(ErrorCode.OK.code(), ErrorCode.OK.msg(), data, null);
    }

    public static <T> ApiResult<T> ok() {
        return ok(null);
    }

    public static <T> ApiResult<T> fail(ErrorCode ec) {
        return new ApiResult<>(ec.code(), ec.msg(), null, null);
    }

    public static <T> ApiResult<T> fail(ErrorCode ec, String msg) {
        return new ApiResult<>(ec.code(), msg == null || msg.isBlank() ? ec.msg() : msg, null, null);
    }

    public ApiResult<T> withTraceId(String traceId) {
        return new ApiResult<>(code, msg, data, traceId);
    }

    public boolean success() {
        return code == ErrorCode.OK.code();
    }
}
