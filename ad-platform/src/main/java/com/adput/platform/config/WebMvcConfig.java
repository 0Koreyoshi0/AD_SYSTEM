package com.adput.platform.config;

import com.adput.platform.auth.AuthInterceptor;
import com.adput.platform.identity.SignatureInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 两套鉴权：
 * <ul>
 *   <li>{@code /openapi/**}：站点之间调用，走 HMAC 签名（管理员类接口除外，见下）</li>
 *   <li>{@code /api/**}：浏览器/前端调用，走 JWT</li>
 * </ul>
 * {@code /openapi/member/**} 是管理员在页面上调用的会员管理接口，因此归入 JWT 鉴权。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final SignatureInterceptor signatureInterceptor;
    private final AuthInterceptor authInterceptor;

    public WebMvcConfig(SignatureInterceptor signatureInterceptor, AuthInterceptor authInterceptor) {
        this.signatureInterceptor = signatureInterceptor;
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(signatureInterceptor)
                .addPathPatterns("/openapi/**")
                .excludePathPatterns("/openapi/member/**");
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/login");
    }
}
