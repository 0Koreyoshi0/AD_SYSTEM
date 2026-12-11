package com.adput.news.revenue;

import com.adput.common.api.ApiResult;
import com.adput.common.constant.SiteCode;
import com.adput.common.sign.SignUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** 调平台 API-12 取本站日结单（连接 1s / 读 2s）。 */
@Component
public class PlatformSettlementClient {

    private static final int CONNECT_TIMEOUT_MS = 1000;
    private static final int READ_TIMEOUT_MS = 2000;

    private final RestClient restClient;
    private final String secret;

    public PlatformSettlementClient(RestClient.Builder builder,
                                    @Value("${adput.news.platform-base-url}") String baseUrl,
                                    @Value("${adput.news.secret}") String secret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(READ_TIMEOUT_MS);
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory).build();
        this.secret = secret;
    }

    public RevenueView settlement(String from, String to) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        ApiResult<Settlement> response = restClient.get()
                .uri(uri -> {
                    var builder = uri.path("/openapi/settlement/daily").queryParam("siteCode", SiteCode.NEWS);
                    if (from != null && !from.isBlank()) {
                        builder = builder.queryParam("from", from);
                    }
                    if (to != null && !to.isBlank()) {
                        builder = builder.queryParam("to", to);
                    }
                    return builder.build();
                })
                .header("X-Site-Code", SiteCode.NEWS)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, SiteCode.NEWS, "", ts, nonce))
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResult<Settlement>>() {
                });
        if (response == null || response.data() == null) {
            throw new IllegalStateException("平台日结接口返回空");
        }
        List<RevenueView.Record> records = response.data().records() == null ? List.of()
                : response.data().records().stream()
                .map(record -> new RevenueView.Record(record.statDate(), record.impressions(),
                        record.clicks(), record.revenue()))
                .toList();
        return new RevenueView(response.data().total(), records, false);
    }

    /** 平台返回结构（只取需要的字段）。 */
    public record Settlement(BigDecimal total, List<Record> records) {
    }

    /** 平台返回的单日记录。 */
    public record Record(LocalDate statDate, long impressions, long clicks, BigDecimal revenue) {
    }
}
