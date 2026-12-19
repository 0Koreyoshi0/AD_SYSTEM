package com.adput.news.event;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.SiteCode;
import com.adput.common.dto.AdEventBatchRequest;
import com.adput.common.dto.AdEventBatchResult;
import com.adput.common.dto.AdEventItem;
import com.adput.common.sign.SignUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import com.adput.common.log.TraceIdInterceptor;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** 调平台 API-10 批量上报事件（连接 1s / 读 2s）。 */
@Component
public class PlatformEventClient {

    private static final int CONNECT_TIMEOUT_MS = 1000;
    private static final int READ_TIMEOUT_MS = 2000;

    private final RestClient restClient;
    private final String secret;

    public PlatformEventClient(RestClient.Builder builder,
                               @Value("${adput.news.platform-base-url}") String baseUrl,
                               @Value("${adput.news.secret}") String secret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(READ_TIMEOUT_MS);
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor(new TraceIdInterceptor())
                .build();
        this.secret = secret;
    }

    public AdEventBatchResult send(List<LocalEvent> events) {
        List<AdEventItem> items = events.stream()
                .map(event -> new AdEventItem(event.getEventId(), event.getAdId(), 0L, null,
                        event.getEventType(), null, null, event.getOccurredAt()))
                .collect(Collectors.toList());
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        ApiResult<AdEventBatchResult> response = restClient.post()
                .uri("/openapi/ad/event/batch")
                .header("X-Site-Code", SiteCode.NEWS)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, SiteCode.NEWS, "", ts, nonce))
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AdEventBatchRequest(SiteCode.NEWS, items))
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResult<AdEventBatchResult>>() {
                });
        return response == null ? null : response.data();
    }
}
