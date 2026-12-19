package com.adput.platform.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

/**
 * 跨域白名单，可配置：{@code adput.cors.allowed-origin-patterns}（逗号分隔）。
 *
 * <p>本地开发默认放行 localhost / 127.0.0.1 任意端口；部署到服务器后必须通过
 * 环境变量把站点自身地址加进来——浏览器对<b>同源 POST 也会带 Origin 头</b>，
 * 不在白名单里会被 CORS 处理器拒绝成 403（表现为“管理员登录不上”）。</p>
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String[] allowedOriginPatterns;

    public CorsConfig(@Value("${adput.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}") String patterns) {
        this.allowedOriginPatterns = Arrays.stream(patterns.split(","))
                .map(String::trim)
                .filter(pattern -> !pattern.isEmpty())
                .toArray(String[]::new);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(allowedOriginPatterns)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Location", "X-Trace-Id")
                .maxAge(3600);
    }
}
