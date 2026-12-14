package com.adput.platform.ad;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.common.sign.SignUtil;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 广告提交与状态机（API-06/15）。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdSubmitTest extends AdDbTestSupport {

    private static final String MALL_SITE = "mall";
    private static final String MALL_SECRET = "mall_secret_dev_change_me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder) {
        return signedAs(builder, MALL_SITE, MALL_SECRET);
    }

    private MockHttpServletRequestBuilder signedAs(MockHttpServletRequestBuilder builder, String siteCode, String secret) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", siteCode)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, siteCode, "", ts, nonce));
    }

    private String submitBody(String landingUrl, String budget, String targetJson) {
        LocalDateTime start = LocalDateTime.now().minusHours(1);
        LocalDateTime end = LocalDateTime.now().plusDays(7);
        return "{\"memberId\":999,\"advertiserId\":999,\"title\":\"测试广告" + System.nanoTime() + "\","
                + "\"description\":\"单测投放\",\"creativeType\":\"IMAGE\","
                + "\"creativeUrl\":\"https://picsum.photos/seed/t/300/250\","
                + "\"landingUrl\":\"" + landingUrl + "\",\"billingType\":\"CPM\","
                + "\"bidPrice\":8.50,\"budgetTotal\":" + budget + ","
                + "\"scheduleStart\":\"" + start + "\",\"scheduleEnd\":\"" + end + "\","
                + "\"target\":" + targetJson + "}";
    }

    private static final String VALID_TARGET = "{\"categoryIds\":[6],\"keywords\":[\"手机\"],"
            + "\"regions\":[\"上海\"],\"hours\":[9,10,11]}";

    @Test
    void submit_成功_状态为AUDITING且余额等于预算() throws Exception {
        String body = submitBody("http://127.0.0.1:8080/product/1", "500.00", VALID_TARGET);
        String json = mockMvc.perform(signed(post("/openapi/ad/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("AUDITING"))
                .andReturn().getResponse().getContentAsString();

        long adId = ((Number) JsonPath.read(json, "$.data.adId")).longValue();
        var ad = adMapper.selectById(adId);
        assertEquals("AUDITING", ad.getStatus());
        assertEquals(0, ad.getBudgetRemaining().compareTo(new BigDecimal("500.00")),
                "预算余额应等于预算总额，实际 " + ad.getBudgetRemaining());
    }

    @Test
    void submit_预算低于10_返回40002() throws Exception {
        String body = submitBody("http://127.0.0.1:8080/product/1", "5.00", VALID_TARGET);
        mockMvc.perform(signed(post("/openapi/ad/submit")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40002));
    }

    @Test
    void submit_javascript落地页_返回40002() throws Exception {
        String body = submitBody("javascript:alert(1)", "500.00", VALID_TARGET);
        mockMvc.perform(signed(post("/openapi/ad/submit")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40002));
    }

    @Test
    void submit_不带定向条件_提交成功() throws Exception {
        // v1.1：提交只管素材/出价/预算/排期，人群定向与投放位置在「投放应答规则」里配
        String emptyTarget = "{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}";
        String body = submitBody("http://127.0.0.1:8080/product/1", "500.00", emptyTarget);
        String json = mockMvc.perform(signed(post("/openapi/ad/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        long adId = ((Number) JsonPath.read(json, "$.data.adId")).longValue();
        assertTrue(adId > 0, "没有定向条件也应能提交，等待广告主后配投放位置");
    }

    @Test
    void offline_审核中广告_返回40901() throws Exception {
        String body = submitBody("http://127.0.0.1:8080/product/1", "300.00", VALID_TARGET);
        String json = mockMvc.perform(signed(post("/openapi/ad/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long adId = ((Number) JsonPath.read(json, "$.data.adId")).longValue();

        mockMvc.perform(signed(post("/openapi/ad/offline"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"operatorId\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    void page_按状态筛选_只返回该状态广告() throws Exception {
        String json = mockMvc.perform(signed(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/openapi/ad/page")).param("status", "ONLINE").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        java.util.List<String> statuses = JsonPath.read(json, "$.data.records[*].status");
        statuses.forEach(s -> assertEquals("ONLINE", s));
    }

    @Test
    void submit_请求体伪造会员与广告主_按签名站点盖章() throws Exception {
        String body = submitBody("http://127.0.0.1:8080/product/1", "500.00", VALID_TARGET);
        String json = mockMvc.perform(signed(post("/openapi/ad/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long adId = ((Number) JsonPath.read(json, "$.data.adId")).longValue();

        var ad = adMapper.selectById(adId);
        assertEquals(2L, ad.getMemberId(), "归属应取签名站点 mall 的会员，而不是请求体里的 999");
        assertEquals(2L, ad.getAdvertiserId(), "广告主应取该会员下的 ADVERTISER 账号，而不是请求体里的 999");
    }

    @Test
    void submit_站点未开通广告主账号_返回40002() throws Exception {
        String body = submitBody("http://127.0.0.1:8080/product/1", "500.00", VALID_TARGET);
        mockMvc.perform(signedAs(post("/openapi/ad/submit"), "video", "video_secret_dev_change_me")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40002));
    }

    @Test
    void resubmit_他人会员的广告_返回40301() throws Exception {
        Ad foreign = new Ad();
        foreign.setMemberId(3L);
        foreign.setAdvertiserId(0L);
        foreign.setTitle("他人会员广告" + System.nanoTime());
        foreign.setDescription("越权重投用");
        foreign.setCreativeType("IMAGE");
        foreign.setCreativeUrl("https://picsum.photos/seed/foreign/300/250");
        foreign.setLandingUrl("http://127.0.0.1:8083/product/1");
        foreign.setBillingType("CPM");
        foreign.setBidPrice(new BigDecimal("9.00"));
        foreign.setBudgetTotal(new BigDecimal("100.00"));
        foreign.setBudgetRemaining(new BigDecimal("100.00"));
        foreign.setScheduleStart(LocalDateTime.now().minusHours(1));
        foreign.setScheduleEnd(LocalDateTime.now().plusDays(3));
        foreign.setTargetJson("{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}");
        foreign.setStatus("REJECTED");
        foreign.setImpressions(0L);
        foreign.setClicks(0L);
        foreign.setVersion(0);
        adMapper.insert(foreign);
        try {
            LocalDateTime start = LocalDateTime.now().minusHours(1);
            LocalDateTime end = LocalDateTime.now().plusDays(7);
            String body = "{\"adId\":" + foreign.getId() + ",\"title\":\"改过的标题\","
                    + "\"description\":\"越权重投\",\"creativeType\":\"IMAGE\","
                    + "\"creativeUrl\":\"https://picsum.photos/seed/hack/300/250\","
                    + "\"landingUrl\":\"http://127.0.0.1:8083/product/1\",\"billingType\":\"CPM\","
                    + "\"bidPrice\":9.00,\"budgetTotal\":100.00,"
                    + "\"scheduleStart\":\"" + start + "\",\"scheduleEnd\":\"" + end + "\","
                    + "\"target\":{\"categoryIds\":[6],\"keywords\":[\"手机\"],"
                    + "\"regions\":[\"上海\"],\"hours\":[9]}}";
            mockMvc.perform(signed(post("/openapi/ad/submit"))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(40301));
        } finally {
            adMapper.deleteById(foreign.getId());
        }
    }
}
