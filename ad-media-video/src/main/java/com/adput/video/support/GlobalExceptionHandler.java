package com.adput.video.support;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.api.ErrorResponses;
import com.adput.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResult<Void>> onBiz(BizException e) {
        return ResponseEntity.status(ErrorResponses.statusOf(e.errorCode()))
                .body(ApiResult.fail(e.errorCode(), e.getMessage()));
    }

    /** 未知路径返回 404 + 40401，而不是 500。 */
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ApiResult<Void>> onNotFound(
            org.springframework.web.servlet.resource.NoResourceFoundException e) {
        return ResponseEntity.status(ErrorResponses.statusOf(ErrorCode.NOT_FOUND))
                .body(ApiResult.fail(ErrorCode.NOT_FOUND, "接口不存在：" + e.getResourcePath()));
    }

    /** 请求体不是合法 JSON 属于调用方问题：400 + 40001，别混成「系统内部错误」。 */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResult<Void>> onUnreadableBody(
            org.springframework.http.converter.HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(ApiResult.fail(ErrorCode.PARAM_INVALID, "请求体不是合法 JSON"));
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
    public ResponseEntity<ApiResult<Void>> onOther(Exception e) {
        log.error("未处理异常", e);
        return ResponseEntity.status(500).body(ApiResult.fail(ErrorCode.INTERNAL_ERROR));
    }
}
