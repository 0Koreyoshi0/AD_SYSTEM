package com.adput.platform.ad;

import com.adput.common.sign.SignUtil;
import com.adput.platform.ad.mapper.AdMapper;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 广告提交与状态机（API-06/15）。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdSubmitTest {

    private static final String PLATFORM_SITE = "platform";
    private static final String PLATFORM_SECRET = "platform_secret_dev_change_me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", PLATFORM_SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(PLATFORM_SECRET, PLATFORM_SITE, "", ts, nonce));
    }

    private String submitBody(String landingUrl, String budget, String targetJson) {
        LocalDateTime start = LocalDateTime.now().minusHours(1);
        LocalDateTime end = LocalDateTime.now().plusDays(7);
        return "{\"memberId\":2,\"advertiserId\":2,\"title\":\"测试广告" + System.nanoTime() + "\","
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
    void submit_定向四维全空_返回40002() throws Exception {
        String emptyTarget = "{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}";
        String body = submitBody("http://127.0.0.1:8080/product/1", "500.00", emptyTarget);
        mockMvc.perform(signed(post("/openapi/ad/submit")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40002));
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
}
