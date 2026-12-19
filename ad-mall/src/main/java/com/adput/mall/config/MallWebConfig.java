package com.adput.mall.config;

import com.adput.mall.auth.MallAuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 电商站鉴权：/api/mall/** 需要本站 JWT；/api/public/** 与登录接口公开。
 */
@Configuration
public class MallWebConfig implements WebMvcConfigurer {

    private final MallAuthInterceptor mallAuthInterceptor;

    public MallWebConfig(MallAuthInterceptor mallAuthInterceptor) {
        this.mallAuthInterceptor = mallAuthInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(mallAuthInterceptor)
                .addPathPatterns("/api/mall/**")
                .excludePathPatterns("/api/mall/login", "/api/mall/register");
    }
}
