package com.adput.common.log;

import com.adput.common.api.ApiResult;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * 响应体回填 traceId：所有 {@link ApiResult} 在写出前带上当前线程的追踪号，
 * 业务代码不用改（{@code ok()} / {@code fail()} 仍然传 null）。
 *
 * <p>只处理 {@code ApiResult}，其它响应体原样放行。</p>
 */
@RestControllerAdvice
public class TraceIdResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof ApiResult<?> result && result.traceId() == null) {
            String traceId = TraceId.current();
            if (traceId != null) {
                return result.withTraceId(traceId);
            }
        }
        return body;
    }
}
