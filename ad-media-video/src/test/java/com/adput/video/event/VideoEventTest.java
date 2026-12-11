package com.adput.video.event;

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

/** 视频站事件上报、点击中转、收益透传（平台可用时）。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class VideoEventTest {

    private static HttpServer stub;
    private static int stubPort;
    private static final AtomicReference<String> LAST_QUERY = new AtomicReference<>();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void platformBaseUrl(DynamicPropertyRegistry registry) throws IOException {
        if (stub == null) {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubPort = stub.getAddress().getPort();
            stub.createContext("/openapi/ad/event/batch", exchange -> respond(exchange,
                    "{\"code\":0,\"msg\":\"ok\",\"data\":{\"accepted\":1,\"duplicated\":0,\"rejected\":0,"
                            + "\"totalCost\":0.0100}}"));
            stub.createContext("/openapi/settlement/daily", exchange -> {
                LAST_QUERY.set(exchange.getRequestURI().getQuery());
                respond(exchange, "{\"code\":0,\"msg\":\"ok\",\"data\":{\"total\":0.3300,\"records\":["
                        + "{\"statDate\":\"2024-06-04\",\"impressions\":3,\"clicks\":1,\"revenue\":0.3300}]}}");
            });
            stub.start();
        }
        registry.add("adput.video.platform-base-url", () -> "http://127.0.0.1:" + stubPort);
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
    void impression_上报成功_本地synced置1() throws Exception {
        String eventId = "video-evt-" + UUID.randomUUID();
        mockMvc.perform(post("/api/event/impression").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":3,\"eventId\":\"" + eventId + "\",\"occurredAt\":\""
                                + LocalDateTime.now() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.synced").value(true));

        List<Integer> synced = jdbc.queryForList(
                "SELECT synced FROM event_local WHERE event_id = ?", Integer.class, eventId);
        assertEquals(List.of(1), synced);
    }

    @Test
    void click_302到落地页() throws Exception {
        mockMvc.perform(get("/ad/click").param("ad", "3").param("target", "http://target.example/v/3"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://target.example/v/3"));
    }

    @Test
    void click_target为空_302到视频站首页() throws Exception {
        mockMvc.perform(get("/ad/click").param("ad", "3"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://127.0.0.1:8083"));
    }

    @Test
    void revenue_按video站点过滤() throws Exception {
        String json = mockMvc.perform(get("/api/publisher/revenue")
                        .param("from", "2024-06-04").param("to", "2024-06-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stale").value(false))
                .andReturn().getResponse().getContentAsString();
        assertEquals(0, new java.math.BigDecimal("0.3300").compareTo(
                new java.math.BigDecimal(JsonPath.read(json, "$.data.total").toString())));
        assertTrue(LAST_QUERY.get().contains("siteCode=video"), "视频站只能拿自己的日结单");
    }
}
