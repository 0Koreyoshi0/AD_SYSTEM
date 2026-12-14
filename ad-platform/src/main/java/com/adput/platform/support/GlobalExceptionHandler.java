package com.adput.platform.support;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 统一异常出口：业务异常按错误码映射 HTTP 状态，未知异常一律 50001。 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResult<Void>> onBizException(BizException e) {
        ErrorCode code = e.errorCode();
        return ResponseEntity.status(ErrorResponses.statusOf(code)).body(ApiResult.fail(code, e.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResult<Void>> onUnreadableBody(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(ApiResult.fail(ErrorCode.PARAM_INVALID, "请求体不是合法 JSON"));
    }

    /** 未知路径不是服务故障：返回 404 + 40401，别让写错的 URL 看起来像后端崩了。 */
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ApiResult<Void>> onNotFound(
            org.springframework.web.servlet.resource.NoResourceFoundException e) {
        return ResponseEntity.status(ErrorResponses.statusOf(ErrorCode.NOT_FOUND))
                .body(ApiResult.fail(ErrorCode.NOT_FOUND, "接口不存在：" + e.getResourcePath()));
    }

    /** 方法用错（如 GET 接口被 POST）不是服务故障：给 405 + 可读提示，别混成 50001。 */
    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResult<Void>> onMethodNotAllowed(
            org.springframework.web.HttpRequestMethodNotSupportedException e) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED)
                .body(ApiResult.fail(ErrorCode.PARAM_INVALID,
                        "不支持的请求方法：" + e.getMethod() + "，请改用 " + e.getSupportedHttpMethods()));
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResult<Void>> onUnexpected(Exception e) {
        log.error("未处理异常", e);
        return ResponseEntity.status(ErrorResponses.statusOf(ErrorCode.INTERNAL_ERROR))
                .body(ApiResult.fail(ErrorCode.INTERNAL_ERROR));
    }
}
