package com.adput.mall.auth;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.SiteCode;
import com.adput.common.dto.IdentityIssueRequest;
import com.adput.common.dto.IdentityIssueResponse;
import com.adput.common.sign.SignUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import com.adput.common.log.TraceIdInterceptor;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/**
 * 调用平台 API-01 换取全局 UID。超时 2s，失败由调用方降级处理（登录照常成功）。
 */
@Component
public class MallIdentityClient {

    private static final int TIMEOUT_MS = 2000;

    private final RestClient restClient;
    private final String secret;

    public MallIdentityClient(RestClient.Builder builder,
                              @Value("${adput.mall.platform-base-url}") String baseUrl,
                              @Value("${adput.mall.secret}") String secret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT_MS);
        factory.setReadTimeout(TIMEOUT_MS);
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor(new TraceIdInterceptor())
                .build();
        this.secret = secret;
    }

    public IdentityIssueResponse issue(String localUserId, String localUserName) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String sign = SignUtil.sign(secret, SiteCode.MALL, "", ts, nonce);
        ApiResult<IdentityIssueResponse> response = restClient.post()
                .uri("/openapi/identity/issue")
                .header("X-Site-Code", SiteCode.MALL)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", sign)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new IdentityIssueRequest(SiteCode.MALL, localUserId, localUserName))
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResult<IdentityIssueResponse>>() {
                });
        return response == null ? null : response.data();
    }
}
