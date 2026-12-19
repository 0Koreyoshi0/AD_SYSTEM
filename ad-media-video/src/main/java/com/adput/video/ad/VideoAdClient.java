package com.adput.video.ad;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.SiteCode;
import com.adput.common.dto.AdServeResponse;
import com.adput.common.sign.SignUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import com.adput.common.log.TraceIdInterceptor;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/** 调平台 API-09 取贴片广告（连接 1s / 读 2s）。 */
@Component
public class VideoAdClient {

    private static final int CONNECT_TIMEOUT_MS = 1000;
    private static final int READ_TIMEOUT_MS = 2000;

    private final RestClient restClient;
    private final String secret;

    public VideoAdClient(RestClient.Builder builder,
                         @Value("${adput.video.platform-base-url}") String baseUrl,
                         @Value("${adput.video.secret}") String secret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(READ_TIMEOUT_MS);
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor(new TraceIdInterceptor())
                .build();
        this.secret = secret;
    }

    public AdServeResponse serve(String slotCode, String uid) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String userKey = uid == null ? "" : uid;
        ApiResult<AdServeResponse> response = restClient.get()
                .uri(uri -> uri.path("/openapi/ad/serve")
                        .queryParam("slotCode", slotCode)
                        .queryParam("siteCode", SiteCode.VIDEO)
                        .queryParamIfPresent("uid", Optional.ofNullable(userKey.isBlank() ? null : userKey))
                        .build())
                .header("X-Site-Code", SiteCode.VIDEO)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Uid", userKey)
                .header("X-Sign", SignUtil.sign(secret, SiteCode.VIDEO, userKey, ts, nonce))
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResult<AdServeResponse>>() {
                });
        if (response == null || response.data() == null) {
            throw new IllegalStateException("平台投放接口返回空");
        }
        return response.data();
    }
}
