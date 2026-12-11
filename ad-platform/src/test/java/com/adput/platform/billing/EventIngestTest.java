package com.adput.platform.billing;

import com.adput.common.sign.SignUtil;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API-10 事件接入：幂等、并发、频次、时间偏差。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class EventIngestTest {

    private static final String SITE = "news";
    private static final String SECRET = "news_secret_dev_change_me";

    @Autowired
    private MockMvc mockMvc;

    private MockHttpServletRequestBuilder signedPost(String body) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return post("/openapi/ad/event/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .header("X-Site-Code", SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(SECRET, SITE, "", ts, nonce));
    }

    private static String eventJson(String eventId, String sessionId, LocalDateTime occurredAt) {
        return "{\"eventId\":\"" + eventId + "\",\"adId\":1,\"slotId\":1,\"uid\":\"U100001\","
                + "\"eventType\":\"IMPRESSION\",\"requestId\":\"req-1\",\"sessionId\":\"" + sessionId + "\","
                + "\"occurredAt\":\"" + occurredAt + "\"}";
    }

    private static String batch(String... events) {
        return "{\"siteCode\":\"news\",\"events\":[" + String.join(",", events) + "]}";
    }

    private String call(String body) throws Exception {
        return mockMvc.perform(signedPost(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void ingest_重复eventId_只计费一次() throws Exception {
        String eventId = "evt-dup-" + UUID.randomUUID();
        String body = batch(eventJson(eventId, "s-1", LocalDateTime.now()));

        String first = call(body);
        assertEquals(1, ((Number) JsonPath.read(first, "$.data.accepted")).intValue());
        assertEquals(0, new java.math.BigDecimal("0.0125").compareTo(
                new java.math.BigDecimal(JsonPath.read(first, "$.data.totalCost").toString())));

        String second = call(body);
        assertEquals(1, ((Number) JsonPath.read(second, "$.data.duplicated")).intValue(), "第二次应识别为重复");
        assertEquals(0, java.math.BigDecimal.ZERO.compareTo(
                new java.math.BigDecimal(JsonPath.read(second, "$.data.totalCost").toString())), "重复事件不能再计费");
    }

    @Test
    void ingest_并发同eventId_不抛异常且只计费一次() throws Exception {
        String body = batch(eventJson("evt-race-" + UUID.randomUUID(), "s-race", LocalDateTime.now()));
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> call(body));
        }
        int accepted = 0;
        try {
            for (Future<String> future : pool.invokeAll(tasks)) {
                String json = future.get();
                accepted += ((Number) JsonPath.read(json, "$.data.accepted")).intValue();
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, accepted, "并发同一 eventId 只能入库一次");
    }

    @Test
    void ingest_超过50条_返回40001() throws Exception {
        List<String> events = new ArrayList<>();
        for (int i = 0; i < 51; i++) {
            events.add(eventJson("evt-over-" + i + "-" + UUID.randomUUID(), "s-over", LocalDateTime.now()));
        }
        mockMvc.perform(signedPost(batch(events.toArray(new String[0]))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void ingest_超频_拒计费但accepted() throws Exception {
        String body = batch(
                eventJson("evt-freq-1-" + UUID.randomUUID(), "s-freq", LocalDateTime.now()),
                eventJson("evt-freq-2-" + UUID.randomUUID(), "s-freq", LocalDateTime.now()));

        String json = call(body);
        assertEquals(2, ((Number) JsonPath.read(json, "$.data.accepted")).intValue(), "两条事件都要入库");
        assertEquals(0, new java.math.BigDecimal("0.0125").compareTo(
                new java.math.BigDecimal(JsonPath.read(json, "$.data.totalCost").toString())),
                "同会话同广告同类型只扣一次");
    }

    @Test
    void ingest_时间偏差超10分钟_计入rejected() throws Exception {
        String body = batch(eventJson("evt-skew-" + UUID.randomUUID(), "s-skew", LocalDateTime.now().minusMinutes(30)));
        String json = call(body);
        assertEquals(1, ((Number) JsonPath.read(json, "$.data.rejected")).intValue());
        assertTrue(java.math.BigDecimal.ZERO.compareTo(
                new java.math.BigDecimal(JsonPath.read(json, "$.data.totalCost").toString())) == 0);
    }
}
