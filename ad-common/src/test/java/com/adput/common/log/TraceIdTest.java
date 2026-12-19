package com.adput.common.log;

import com.adput.common.api.ApiResult;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TraceIdTest {

    @AfterEach
    void clean() {
        TraceId.clear();
    }

    @Test
    void fromHeader_有值_原样使用() {
        assertEquals("abc123", TraceId.fromHeader("  abc123  "));
    }

    @Test
    void fromHeader_为空_生成16位() {
        String id = TraceId.fromHeader(null);
        assertNotNull(id);
        assertEquals(16, id.length());
        assertTrue(id.matches("[0-9a-f]{16}"));
    }

    @Test
    void fromHeader_超长_截断到64() {
        assertEquals(64, TraceId.fromHeader("x".repeat(100)).length());
    }

    @Test
    void put_current_clear_读写一致() {
        TraceId.put("t-1");
        assertEquals("t-1", TraceId.current());
        TraceId.clear();
        assertNull(TraceId.current());
    }

    @Test
    void filter_无追踪号请求头_生成并回写响应头() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> inChain = new AtomicReference<>();
        FilterChain chain = (req, res) -> inChain.set(TraceId.current());

        new TraceIdFilter().doFilter(request, response, chain);

        String header = response.getHeader(TraceId.HEADER);
        assertNotNull(header);
        assertEquals(16, header.length());
        assertEquals(header, inChain.get(), "链内与响应头必须是同一个追踪号");
        assertNull(TraceId.current(), "请求结束必须清理 MDC");
    }

    @Test
    void filter_带追踪号请求头_原样透传() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");
        request.addHeader(TraceId.HEADER, "trace-abc");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
        };

        new TraceIdFilter().doFilter(request, response, chain);

        assertEquals("trace-abc", response.getHeader(TraceId.HEADER));
    }

    @Test
    void advice_回填traceId_且不覆盖已有值() {
        TraceIdResponseAdvice advice = new TraceIdResponseAdvice();
        TraceId.put("t-2");

        Object filled = advice.beforeBodyWrite(ApiResult.ok("x"), null, MediaType.APPLICATION_JSON,
                null, null, null);
        assertTrue(filled instanceof ApiResult<?>);
        assertEquals("t-2", ((ApiResult<?>) filled).traceId());

        Object kept = advice.beforeBodyWrite(ApiResult.ok("x").withTraceId("keep"), null,
                MediaType.APPLICATION_JSON, null, null, null);
        assertEquals("keep", ((ApiResult<?>) kept).traceId());
    }
}
