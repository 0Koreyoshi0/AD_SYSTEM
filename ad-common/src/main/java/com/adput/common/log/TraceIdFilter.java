package com.adput.common.log;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 入口追踪号过滤器：请求进来时取 {@code X-Trace-Id}（没有就生成），
 * 写入 MDC 并在响应头回写，便于前端/排障按同一个号查全链路日志。
 *
 * <p>只做「追踪 + 清理」，不做鉴权与业务；各站以 Bean 形式注册即可。</p>
 */
public class TraceIdFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String traceId = TraceId.fromHeader(request.getHeader(TraceId.HEADER));
        TraceId.put(traceId);
        response.setHeader(TraceId.HEADER, traceId);
        long begin = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } finally {
            statusLog(request, response, traceId, begin);
            TraceId.clear();
        }
    }

    /** 仅对 /api、/openapi、/ad 记一条完成日志（都是排障入口）。 */
    private void statusLog(HttpServletRequest request, HttpServletResponse response,
                           String traceId, long begin) {
        String uri = request.getRequestURI();
        if (!uri.startsWith("/api/") && !uri.startsWith("/openapi/") && !uri.startsWith("/ad/")) {
            return;
        }
        long cost = System.currentTimeMillis() - begin;
        log.debug("request method={} uri={} status={} costMs={} traceId={}",
                request.getMethod(), uri, response.getStatus(), cost, traceId);
    }
}
