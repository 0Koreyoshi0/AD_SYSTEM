package com.adput.video.auth;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.SiteCode;
import com.adput.common.dto.IdentityIssueRequest;
import com.adput.common.dto.IdentityIssueResponse;
import com.adput.common.dto.IdentityMergeRequest;
import com.adput.common.sign.SignUtil;
import com.adput.common.log.TraceIdInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/** 调平台 API-01 换全局 UID / API-03 合并画像（超时 2s，失败由调用方降级）。 */
@Component
public class VideoIdentityClient {

    private static final int TIMEOUT_MS = 2000;

    private final RestClient restClient;
    private final String secret;

    public VideoIdentityClient(RestClient.Builder builder,
                               @Value("${adput.video.platform-base-url}") String baseUrl,
                               @Value("${adput.video.secret}") String secret) {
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
        ApiResult<IdentityIssueResponse> response = restClient.post()
                .uri("/openapi/identity/issue")
                .header("X-Site-Code", SiteCode.VIDEO)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, SiteCode.VIDEO, "", ts, nonce))
                .contentType(MediaType.APPLICATION_JSON)
                .body(new IdentityIssueRequest(SiteCode.VIDEO, localUserId, localUserName))
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResult<IdentityIssueResponse>>() {
                });
        return response == null ? null : response.data();
    }

    /** 跨站账号绑定：把观众自己的 UID 兴趣合并进电商 UID。失败返回 false，不阻断绑定。 */
    public boolean merge(String fromUid, String toUid) {
        try {
            long ts = System.currentTimeMillis();
            String nonce = UUID.randomUUID().toString();
            ApiResult<Void> response = restClient.post()
                    .uri("/openapi/identity/merge")
                    .header("X-Site-Code", SiteCode.VIDEO)
                    .header("X-Ts", String.valueOf(ts))
                    .header("X-Nonce", nonce)
                    .header("X-Sign", SignUtil.sign(secret, SiteCode.VIDEO, "", ts, nonce))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new IdentityMergeRequest(fromUid, toUid))
                    .retrieve()
                    .body(new ParameterizedTypeReference<ApiResult<Void>>() {
                    });
            return response != null && response.code() == 0;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
