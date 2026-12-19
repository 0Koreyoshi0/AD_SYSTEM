package com.adput.common.log;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * 全链路追踪号：入口生成 / 读取请求头，写入 MDC 供日志输出，跨站调用随 {@code X-Trace-Id} 透传。
 *
 * <p>只放契约，不含业务；各站通过 {@link TraceIdFilter} 自动启用。</p>
 */
public final class TraceId {

    /** 请求头 / 响应头名；跨站调用统一使用。 */
    public static final String HEADER = "X-Trace-Id";
    /** MDC 中的键；Logback 模板里以 %X{traceId} 引用。 */
    public static final String MDC_KEY = "traceId";

    private TraceId() {
    }

    /** 从请求头取值；为空则生成一个 16 位十六进制号。生成结果去掉连字符。 */
    public static String fromHeader(String header) {
        if (header != null && !header.isBlank()) {
            String value = header.trim();
            if (value.length() <= 64) {
                return value;
            }
            return value.substring(0, 64);
        }
        return generate();
    }

    /** 生成 16 位十六进制追踪号。 */
    public static String generate() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    /** 当前线程的追踪号；没有上下文时返回 null。 */
    public static String current() {
        return MDC.get(MDC_KEY);
    }

    /** 写入当前线程 MDC。 */
    public static void put(String traceId) {
        if (traceId == null || traceId.isBlank()) {
            MDC.remove(MDC_KEY);
            return;
        }
        MDC.put(MDC_KEY, traceId);
    }

    /** 清理当前线程 MDC（线程池复用线程时必须调用）。 */
    public static void clear() {
        MDC.remove(MDC_KEY);
    }
}
