package com.adput.mall.ad;

import com.adput.mall.support.MallDbTestSupport;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 电商站投放入口：透传平台 + 写 ad_ref + 越权保护。平台用 JDK HttpServer 打桩。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class MallAdFlowTest extends MallDbTestSupport {

    private static final java.util.concurrent.atomic.AtomicLong AD_ID_SEQ =
            new java.util.concurrent.atomic.AtomicLong(100000 + (System.currentTimeMillis() % 900000));
    private static final String DEMO_HASH = "$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG";
    private static final AtomicBoolean REJECT = new AtomicBoolean(false);
    /** 平台 /openapi/ad/page 的返回体，测试里按需替换。 */
    private static final java.util.concurrent.atomic.AtomicReference<String> PAGE_BODY =
            new java.util.concurrent.atomic.AtomicReference<>(
                    "{\"code\":0,\"msg\":\"ok\",\"data\":{\"records\":[],\"total\":0,\"page\":1,\"size\":100}}");

    private static HttpServer stub;
    private static int stubPort;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdRefMapper adRefMapper;

    @Autowired
    private com.adput.mall.auth.MerchantMapper merchantMapper;

    @DynamicPropertySource
    static void platformBaseUrl(DynamicPropertyRegistry registry) throws IOException {
        if (stub == null) {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubPort = stub.getAddress().getPort();
            stub.createContext("/openapi/ad/submit", exchange -> {
                long adId = AD_ID_SEQ.getAndIncrement();
                if (REJECT.get()) {
                    reply(exchange, 400, "{\"code\":40002,\"msg\":\"预算不得低于 10 元\"}");
                } else {
                    reply(exchange, 200, "{\"code\":0,\"msg\":\"ok\",\"data\":{\"adId\":" + adId
                            + ",\"status\":\"AUDITING\"}}");
                }
            });
            stub.createContext("/openapi/ad/page", exchange -> reply(exchange, 200, PAGE_BODY.get()));
            stub.createContext("/openapi/stat/ad", exchange -> reply(exchange, 200,
                    "{\"code\":0,\"msg\":\"ok\",\"data\":{\"impressions\":120,\"clicks\":7}}"));
            stub.start();
        }
        registry.add("adput.mall.platform-base-url", () -> "http://127.0.0.1:" + stubPort);
    }

    private static void reply(com.sun.net.httpserver.HttpExchange exchange, int status, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @AfterAll
    static void stopStub() {
        if (stub != null) {
            stub.stop(0);
        }
    }

    @BeforeEach
    void resetMode() {
        REJECT.set(false);
        PAGE_BODY.set("{\"code\":0,\"msg\":\"ok\",\"data\":{\"records\":[],\"total\":0,\"page\":1,\"size\":100}}");
    }

    private String login(String username) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"Admin@123\",\"userType\":\"MERCHANT\"}";
        String json = mockMvc.perform(post("/api/mall/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    private String adBody() {
        LocalDateTime start = LocalDateTime.now().minusHours(1);
        LocalDateTime end = LocalDateTime.now().plusDays(3);
        return "{\"memberId\":2,\"advertiserId\":2,\"title\":\"商城投放" + System.nanoTime() + "\","
                + "\"creativeType\":\"IMAGE\",\"creativeUrl\":\"https://picsum.photos/seed/m/300/250\","
                + "\"landingUrl\":\"http://127.0.0.1:8080/product/1\",\"billingType\":\"CPM\","
                + "\"bidPrice\":6.00,\"budgetTotal\":200.00,"
                + "\"scheduleStart\":\"" + start + "\",\"scheduleEnd\":\"" + end + "\","
                + "\"target\":{\"categoryIds\":[6],\"keywords\":[\"手机\"],\"regions\":[\"上海\"],\"hours\":[9]}}";
    }

    @Test
    void createAd_透传平台并写ad_ref() throws Exception {
        String token = login("malladmin");
        String json = mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.platformAdId").isNumber())
                .andExpect(jsonPath("$.data.status").value("AUDITING"))
                .andReturn().getResponse().getContentAsString();

        long platformAdId = ((Number) JsonPath.read(json, "$.data.platformAdId")).longValue();
        long count = adRefMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<AdRef>()
                        .eq("platform_ad_id", platformAdId));
        assertEquals(1, count, "应写入一条 ad_ref");
    }

    @Test
    void createAd_平台报40002_原样返回() throws Exception {
        REJECT.set(true);
        String token = login("malladmin");
        mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40002));
    }

    @Test
    void listAd_平台可达_同步状态() throws Exception {
        String token = login("malladmin");
        String json = mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long platformAdId = ((Number) JsonPath.read(json, "$.data.platformAdId")).longValue();
        PAGE_BODY.set(pageOf(platformAdId, "ONLINE", null, null));

        mockMvc.perform(get("/api/mall/ad").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].stale").value(false))
                .andExpect(jsonPath("$.data[0].status").value("ONLINE"));
    }

    @Test
    void listAd_平台给出驳回理由_同步到本地引用() throws Exception {
        String token = login("malladmin");
        String json = mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long platformAdId = ((Number) JsonPath.read(json, "$.data.platformAdId")).longValue();
        PAGE_BODY.set(pageOf(platformAdId, "REJECTED", "素材含违规内容", "2026-12-14T10:00:00"));

        mockMvc.perform(get("/api/mall/ad").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("REJECTED"))
                .andExpect(jsonPath("$.data[0].rejectReason").value("素材含违规内容"))
                .andExpect(jsonPath("$.data[0].auditAt").exists());
    }

    @Test
    void 重投_已下线广告_回到待审并更新引用() throws Exception {
        String token = login("malladmin");
        String json = mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long platformAdId = ((Number) JsonPath.read(json, "$.data.platformAdId")).longValue();
        PAGE_BODY.set(pageOf(platformAdId, "OFFLINE", null, null));

        // 重投：带 adId（平台广告 ID）+ 改预算（实质内容）
        String resubmitBody = "{\"adId\":" + platformAdId + "," + adBody().substring(1)
                .replace("\"budgetTotal\":200.00", "\"budgetTotal\":300.00");
        mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(resubmitBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("AUDITING"))
                .andExpect(jsonPath("$.data.platformAdId").value(platformAdId));

        AdRef ref = adRefMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<AdRef>()
                        .eq("platform_ad_id", platformAdId));
        assertEquals("AUDITING", ref.getStatus(), "重投后本地引用应回到待审");
        assertEquals(0, ref.getRejectReason() == null ? 0 : ref.getRejectReason().length(), "重投应清空驳回理由");
    }

    @Test
    void 重投_他人广告_返回40301() throws Exception {
        long foreignPlatformAdId = AD_ID_SEQ.incrementAndGet();
        AdRef foreign = new AdRef();
        foreign.setMerchantId(987654L);
        foreign.setPlatformAdId(foreignPlatformAdId);
        foreign.setTitle("别人的广告");
        foreign.setStatus("OFFLINE");
        foreign.setSyncedAt(LocalDateTime.now());
        adRefMapper.insert(foreign);

        String token = login("malladmin");
        String resubmitBody = "{\"adId\":" + foreignPlatformAdId + "," + adBody().substring(1);
        mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(resubmitBody))
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void 列表_平台查无此广告_标记详情不可用() throws Exception {
        String token = login("malladmin");
        String json = mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long platformAdId = ((Number) JsonPath.read(json, "$.data.platformAdId")).longValue();
        // 平台列表里没有这条广告（历史引用/测试残留），详情只能为空
        PAGE_BODY.set(pageOf(platformAdId + 999_999L, "ONLINE", null, null));

        mockMvc.perform(get("/api/mall/ad").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].platformAdId").value(platformAdId))
                .andExpect(jsonPath("$.data[0].detailAvailable").value(false))
                .andExpect(jsonPath("$.data[0].stale").value(false));
    }

    @Test
    void 列表_平台可达_详情可用() throws Exception {
        String token = login("malladmin");
        String json = mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long platformAdId = ((Number) JsonPath.read(json, "$.data.platformAdId")).longValue();
        PAGE_BODY.set(pageOf(platformAdId, "ONLINE", null, null));

        mockMvc.perform(get("/api/mall/ad").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].detailAvailable").value(true));
    }

    /** 拼一个平台 /openapi/ad/page 的返回体。 */
    private static String pageOf(long platformAdId, String status, String rejectReason, String auditAt) {
        StringBuilder record = new StringBuilder("{\"id\":").append(platformAdId)
                .append(",\"memberId\":1,\"title\":\"t\",\"status\":\"").append(status).append('"');
        if (rejectReason != null) {
            record.append(",\"rejectReason\":\"").append(rejectReason).append('"');
        }
        if (auditAt != null) {
            record.append(",\"auditAt\":\"").append(auditAt).append('"');
        }
        record.append('}');
        return "{\"code\":0,\"msg\":\"ok\",\"data\":{\"records\":[" + record
                + "],\"total\":1,\"page\":1,\"size\":100}}";
    }

    @Test
    void stat_非本人广告_返回40301() throws Exception {
        String ownerToken = login("malladmin");
        String json = mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long localId = ((Number) JsonPath.read(json, "$.data.id")).longValue();

        String other = "statother" + (System.currentTimeMillis() % 1000000);
        var merchant = new com.adput.mall.auth.Merchant();
        merchant.setMerchantName("别家店");
        merchant.setUsername(other);
        merchant.setPasswordHash(DEMO_HASH);
        merchant.setStatus(1);
        merchantMapper.insert(merchant);
        String otherToken = login(other);

        mockMvc.perform(get("/api/mall/ad/" + localId + "/stat").header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void stat_本人广告_透传平台数据() throws Exception {
        String token = login("malladmin");
        String json = mockMvc.perform(post("/api/mall/ad").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(adBody()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long localId = ((Number) JsonPath.read(json, "$.data.id")).longValue();

        String stat = mockMvc.perform(get("/api/mall/ad/" + localId + "/stat")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        assertEquals(120, ((Number) JsonPath.read(stat, "$.data.impressions")).intValue());
    }
}
