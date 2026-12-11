package com.adput.video.revenue;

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

/** 调平台 API-12 取视频站日结单。 */
@Component
public class PlatformSettlementClient {

    private final RestClient restClient;
    private final String secret;

    public PlatformSettlementClient(RestClient.Builder builder,
                                    @Value("${adput.video.platform-base-url}") String baseUrl,
                                    @Value("${adput.video.secret}") String secret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(2000);
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory).build();
        this.secret = secret;
    }

    public RevenueView settlement(String from, String to) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        ApiResult<Settlement> response = restClient.get()
                .uri(uri -> {
                    var builder = uri.path("/openapi/settlement/daily").queryParam("siteCode", SiteCode.VIDEO);
                    if (from != null && !from.isBlank()) {
                        builder = builder.queryParam("from", from);
                    }
                    if (to != null && !to.isBlank()) {
                        builder = builder.queryParam("to", to);
                    }
                    return builder.build();
                })
                .header("X-Site-Code", SiteCode.VIDEO)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, SiteCode.VIDEO, "", ts, nonce))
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

    /** 平台返回结构。 */
    public record Settlement(BigDecimal total, List<Record> records) {
    }

    /** 平台返回的单日记录。 */
    public record Record(LocalDate statDate, long impressions, long clicks, BigDecimal revenue) {
    }
}
