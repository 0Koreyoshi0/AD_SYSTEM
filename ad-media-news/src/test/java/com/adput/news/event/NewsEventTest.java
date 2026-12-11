package com.adput.news.event;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 曝光上报、点击中转、收益透传（平台可用时）。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class NewsEventTest {

    private static HttpServer stub;
    private static int stubPort;
    private static final AtomicReference<String> LAST_SITE_QUERY = new AtomicReference<>();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void platformBaseUrl(DynamicPropertyRegistry registry) throws IOException {
        if (stub == null) {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubPort = stub.getAddress().getPort();
            stub.createContext("/openapi/ad/event/batch", exchange -> {
                String body = "{\"code\":0,\"msg\":\"ok\",\"data\":{\"accepted\":1,\"duplicated\":0,"
                        + "\"rejected\":0,\"totalCost\":0.0125}}";
                respond(exchange, body);
            });
            stub.createContext("/openapi/settlement/daily", exchange -> {
                LAST_SITE_QUERY.set(exchange.getRequestURI().getQuery());
                String body = "{\"code\":0,\"msg\":\"ok\",\"data\":{\"total\":0.5200,\"records\":["
                        + "{\"statDate\":\"2024-06-03\",\"impressions\":2,\"clicks\":1,\"revenue\":0.5200}]}}";
                respond(exchange, body);
            });
            stub.start();
        }
        registry.add("adput.news.platform-base-url", () -> "http://127.0.0.1:" + stubPort);
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @AfterAll
    static void stopStub() {
        if (stub != null) {
            stub.stop(0);
        }
    }

    @Test
    void impression_批量上报成功_本地synced置1() throws Exception {
        String eventId = "news-evt-" + UUID.randomUUID();
        mockMvc.perform(post("/api/event/impression").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":1,\"eventId\":\"" + eventId + "\",\"occurredAt\":\""
                                + LocalDateTime.now() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.synced").value(true));

        List<Integer> synced = jdbc.queryForList(
                "SELECT synced FROM event_local WHERE event_id = ?", Integer.class, eventId);
        assertEquals(List.of(1), synced, "上报成功后本地必须置 synced=1");
    }

    @Test
    void click_上报成功_302到落地页() throws Exception {
        MvcResult result = mockMvc.perform(get("/ad/click")
                        .param("ad", "1").param("req", "req-1")
                        .param("target", "http://target.example/p/1"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://target.example/p/1"))
                .andReturn();
        assertTrue(result.getResponse().getStatus() == 302);
    }

    @Test
    void click_target为空_302到站点首页() throws Exception {
        mockMvc.perform(get("/ad/click").param("ad", "1"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://127.0.0.1:8082"));
    }

    @Test
    void revenue_透传平台日结且按本站过滤() throws Exception {
        String json = mockMvc.perform(get("/api/publisher/revenue")
                        .param("from", "2024-06-03").param("to", "2024-06-03"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.stale").value(false))
                .andReturn().getResponse().getContentAsString();

        assertEquals(0, new java.math.BigDecimal("0.5200").compareTo(
                new java.math.BigDecimal(JsonPath.read(json, "$.data.total").toString())));
        assertTrue(LAST_SITE_QUERY.get().contains("siteCode=news"), "必须按本站 siteCode 过滤，不能拿全平台数据");
    }
}
