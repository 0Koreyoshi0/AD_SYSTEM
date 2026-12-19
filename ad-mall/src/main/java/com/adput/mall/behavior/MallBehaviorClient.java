package com.adput.mall.behavior;

import com.adput.common.constant.SiteCode;
import com.adput.common.dto.BehaviorReportRequest;
import com.adput.common.sign.SignUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import com.adput.common.log.TraceIdInterceptor;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.UUID;

/** 调用平台 API-03 上报行为，超时 2s。 */
@Component
public class MallBehaviorClient {

    private static final int TIMEOUT_MS = 2000;

    private final RestClient restClient;
    private final String secret;

    public MallBehaviorClient(RestClient.Builder builder,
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

    public void report(BrowseLog log, String categoryName) {
        String uid = log.getPlatformUid();
        if (uid == null || uid.isBlank()) {
            throw new IllegalStateException("缺少全局 UID，无法上报行为");
        }
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String sign = SignUtil.sign(secret, SiteCode.MALL, uid, ts, nonce);
        BehaviorReportRequest body = new BehaviorReportRequest(
                SiteCode.MALL, uid, String.valueOf(log.getProductId()), null,
                log.getCategoryId() == null ? null : String.valueOf(log.getCategoryId()), categoryName,
                log.getKeywords(), log.getStaySeconds(), LocalDateTime.now());
        restClient.post()
                .uri("/openapi/behavior/browse")
                .header("X-Site-Code", SiteCode.MALL)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Uid", uid)
                .header("X-Sign", sign)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }
}
