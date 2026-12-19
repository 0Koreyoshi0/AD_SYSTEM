package com.adput.common.log;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

/**
 * 出站请求透传追踪号：把当前线程 MDC 里的 traceId 写进 {@code X-Trace-Id}，
 * 平台与站点之间调用即可在日志里串起来。
 *
 * <p>没有当前追踪号时不加头（定时任务、后台线程等场景保持原样）。</p>
 */
public class TraceIdInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body,
                                        ClientHttpRequestExecution execution) throws IOException {
        String traceId = TraceId.current();
        if (traceId != null && !traceId.isBlank()) {
            request.getHeaders().set(TraceId.HEADER, traceId);
        }
        return execution.execute(request, body);
    }
}
