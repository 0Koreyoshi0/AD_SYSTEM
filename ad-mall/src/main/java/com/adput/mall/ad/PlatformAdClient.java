package com.adput.mall.ad;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.constant.SiteCode;
import com.adput.common.dto.AdSubmitRequest;
import com.adput.common.dto.AdSubmitResult;
import com.adput.common.dto.PageView;
import com.adput.common.exception.BizException;
import com.adput.common.sign.SignUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import com.adput.common.log.TraceIdInterceptor;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * 调用平台广告接口（API-06 提交、列表查询）。
 * 平台返回业务错误时，把错误码原样翻译成本站异常，前端看到的 code 与平台一致。
 */
@Component
public class PlatformAdClient {

    private static final int TIMEOUT_MS = 3000;

    private final RestClient restClient;
    private final String secret;
    private final ObjectMapper objectMapper;

    public PlatformAdClient(RestClient.Builder builder, ObjectMapper objectMapper,
                            @Value("${adput.mall.platform-base-url}") String baseUrl,
                            @Value("${adput.mall.secret}") String secret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT_MS);
        factory.setReadTimeout(TIMEOUT_MS);
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor(new TraceIdInterceptor())
                .build();
        this.objectMapper = objectMapper;
        this.secret = secret;
    }

    public AdSubmitResult submit(AdSubmitRequest request) {
        ApiResult<AdSubmitResult> response = restClient.post()
                .uri("/openapi/ad/submit")
                .headers(headers -> putSignedHeaders(headers))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(status -> status.isError(), (req, res) -> {
                    throw translate(res.getBody().readAllBytes());
                })
                .body(new ParameterizedTypeReference<ApiResult<AdSubmitResult>>() {
                });
        if (response == null || response.data() == null) {
            throw new BizException(ErrorCode.DEPENDENCY_UNAVAILABLE, "平台返回空结果");
        }
        return response.data();
    }

    /** 取本站点自己的广告（平台按站点会员收口，无需传会员 ID）。 */
    public List<PageViewItem> pageByOwnAds() {
        ApiResult<PageView<PageViewItem>> response = restClient.get()
                .uri(uri -> uri.path("/openapi/ad/page")
                        .queryParam("page", 1)
                        .queryParam("size", 100)
                        .build())
                .headers(headers -> putSignedHeaders(headers))
                .retrieve()
                .onStatus(status -> status.isError(), (req, res) -> {
                    throw translate(res.getBody().readAllBytes());
                })
                .body(new ParameterizedTypeReference<ApiResult<PageView<PageViewItem>>>() {
                });
        if (response == null || response.data() == null || response.data().records() == null) {
            return List.of();
        }
        return response.data().records();
    }

    private void putSignedHeaders(org.springframework.http.HttpHeaders headers) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        headers.add("X-Site-Code", SiteCode.MALL);
        headers.add("X-Ts", String.valueOf(ts));
        headers.add("X-Nonce", nonce);
        headers.add("X-Sign", SignUtil.sign(secret, SiteCode.MALL, "", ts, nonce));
    }

    /** 平台错误体 → 同码异常。 */
    private BizException translate(byte[] body) {
        try {
            ApiResult<?> result = objectMapper.readValue(new String(body, StandardCharsets.UTF_8),
                    objectMapper.getTypeFactory().constructParametricType(ApiResult.class, Object.class));
            ErrorCode code = ErrorCode.of(result.code());
            return new BizException(code, result.msg() == null ? code.msg() : result.msg());
        } catch (Exception e) {
            return new BizException(ErrorCode.DEPENDENCY_UNAVAILABLE, "平台返回无法解析");
        }
    }

    /**
     * 平台广告列表项：除状态外还带审核结果与投放参数，
     * 供电商站「我的广告」展示驳回理由、回填重投表单（本站不另存广告详情）。
     */
    public record PageViewItem(Long id, Long memberId, String title, String status,
                               String rejectReason, java.time.LocalDateTime auditAt,
                               String creativeType, String creativeUrl, String landingUrl,
                               String billingType, java.math.BigDecimal bidPrice,
                               java.math.BigDecimal budgetTotal, java.math.BigDecimal budgetRemaining,
                               java.time.LocalDateTime scheduleStart, java.time.LocalDateTime scheduleEnd,
                               String targetJson) {
    }
}
