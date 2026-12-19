package com.adput.common.log;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * traceId 的自动配置：通过 {@code META-INF/spring/...AutoConfiguration.imports} 在四站自动生效，
 * 站点无需改代码。
 */
@AutoConfiguration
public class TraceIdAutoConfig {

    @Bean
    public TraceIdFilter traceIdFilter() {
        return new TraceIdFilter();
    }

    @Bean
    public TraceIdResponseAdvice traceIdResponseAdvice() {
        return new TraceIdResponseAdvice();
    }
}
