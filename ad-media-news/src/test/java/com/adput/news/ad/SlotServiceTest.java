package com.adput.news.ad;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 新闻站广告位：带签名请求平台、uid 缺失不打扰平台。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class SlotServiceTest {

    private static HttpServer stub;
    private static int stubPort;
    private static final AtomicReference<String> LAST_SIGN = new AtomicReference<>();
    private static final AtomicReference<String> LAST_UID_HEADER = new AtomicReference<>();

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void platformBaseUrl(DynamicPropertyRegistry registry) throws IOException {
        if (stub == null) {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubPort = stub.getAddress().getPort();
            stub.createContext("/openapi/ad/serve", exchange -> {
                LAST_SIGN.set(exchange.getRequestHeaders().getFirst("X-Sign"));
                LAST_UID_HEADER.set(exchange.getRequestHeaders().getFirst("X-Uid"));
                String body = "{\"code\":0,\"msg\":\"ok\",\"data\":{\"requestId\":\"req-1\",\"fallback\":false,"
                        + "\"ads\":[{\"adId\":1,\"title\":\"旗舰手机直降\",\"imgUrl\":\"https://img/1.jpg\","
                        + "\"clickUrl\":\"http://127.0.0.1:8080/product/1\"}]}}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            stub.start();
        }
        registry.add("adput.news.platform-base-url", () -> "http://127.0.0.1:" + stubPort);
    }

    @AfterAll
    static void stopStub() {
        if (stub != null) {
            stub.stop(0);
        }
    }

    @Test
    void slotAds_正常_带签名请求平台并返回广告() throws Exception {
        String json = mockMvc.perform(get("/api/slot/news_banner/ads").param("uid", "U100001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.fallback").value(false))
                .andReturn().getResponse().getContentAsString();

        List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
        assertEquals(List.of(1), ids);
        assertTrue(LAST_SIGN.get() != null && !LAST_SIGN.get().isBlank(), "必须带 X-Sign 调平台");
        assertEquals("U100001", LAST_UID_HEADER.get(), "X-Uid 必须透传，平台据此查兴趣");
    }

    @Test
    void slotAds_uid缺失_返回空列表且200() throws Exception {
        String json = mockMvc.perform(get("/api/slot/news_banner/ads"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
        assertTrue(ids.isEmpty(), "无 UID 时返回空列表而不是报错");
        assertFalse((Boolean) JsonPath.read(json, "$.data.fallback"), "这不是降级，是明确的不个性化");
    }
}
