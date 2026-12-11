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

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResult<Void>> onOther(Exception e) {
        log.error("未处理异常", e);
        return ResponseEntity.status(500).body(ApiResult.fail(ErrorCode.INTERNAL_ERROR));
    }
}
