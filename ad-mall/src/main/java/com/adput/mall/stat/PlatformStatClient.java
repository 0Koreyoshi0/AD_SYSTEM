package com.adput.mall.stat;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.constant.SiteCode;
import com.adput.common.exception.BizException;
import com.adput.common.sign.SignUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import com.adput.common.log.TraceIdInterceptor;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** 透传平台效果统计接口（API-11）。 */
@Component
public class PlatformStatClient {

    private static final int TIMEOUT_MS = 3000;

    private final RestClient restClient;
    private final String secret;
    private final ObjectMapper objectMapper;

    public PlatformStatClient(RestClient.Builder builder, ObjectMapper objectMapper,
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

    public Object stat(long platformAdId, String from, String to) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        ApiResult<Object> response = restClient.get()
                .uri(uri -> {
                    var builder = uri.path("/openapi/stat/ad/" + platformAdId);
                    if (from != null && !from.isBlank()) {
                        builder = builder.queryParam("from", from);
                    }
                    if (to != null && !to.isBlank()) {
                        builder = builder.queryParam("to", to);
                    }
                    return builder.build();
                })
                .header("X-Site-Code", SiteCode.MALL)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, SiteCode.MALL, "", ts, nonce))
                .retrieve()
                .onStatus(status -> status.isError(), (req, res) -> {
                    throw translate(res.getBody().readAllBytes());
                })
                .body(new ParameterizedTypeReference<ApiResult<Object>>() {
                });
        return response == null ? null : response.data();
    }

    private BizException translate(byte[] body) {
        try {
            ApiResult<?> result = objectMapper.readValue(new String(body, StandardCharsets.UTF_8),
                    objectMapper.getTypeFactory().constructParametricType(ApiResult.class, Object.class));
            ErrorCode code = ErrorCode.of(result.code());
            return new BizException(code, result.msg() == null ? code.msg() : result.msg());
        } catch (Exception e) {
            return new BizException(ErrorCode.DEPENDENCY_UNAVAILABLE, "平台统计接口不可用");
        }
    }
}
