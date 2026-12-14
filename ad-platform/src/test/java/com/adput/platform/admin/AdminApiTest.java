package com.adput.platform.admin;

import com.adput.platform.support.AdDbTestSupport;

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
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理端 JWT 通道（{@code /api/admin/**}）：浏览器不持密钥，改由服务端用管理员 JWT 调用。
 * 这是 T20 前端审核页/兴趣页的数据来源。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdminApiTest extends AdDbTestSupport {

    private static final String MALL_SITE = "mall";
    private static final String MALL_SECRET = "mall_secret_dev_change_me";
    private static final String PASSWORD = "Admin@123";
    private static final String TARGET = "{\"categoryIds\":[6],\"keywords\":[\"手机\"],"
            + "\"regions\":[\"上海\"],\"hours\":[9,10]}";

    @Autowired
    private MockMvc mockMvc;

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", MALL_SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(MALL_SECRET, MALL_SITE, "", ts, nonce));
    }

    private String login(String username) throws Exception {
        String json = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    private String submitBody() {
        LocalDateTime start = LocalDateTime.now().minusHours(1);
        LocalDateTime end = LocalDateTime.now().plusDays(7);
        return "{\"memberId\":2,\"advertiserId\":2,\"title\":\"管理端审核" + System.nanoTime() + "\","
                + "\"creativeType\":\"IMAGE\",\"creativeUrl\":\"https://picsum.photos/seed/b/300/250\","
                + "\"landingUrl\":\"http://127.0.0.1:8080/product/1\",\"billingType\":\"CPM\","
                + "\"bidPrice\":8.50,\"budgetTotal\":400.00,"
                + "\"scheduleStart\":\"" + start + "\",\"scheduleEnd\":\"" + end + "\","
                + "\"target\":" + TARGET + "}";
    }

    private long submitAd() throws Exception {
        String json = mockMvc.perform(signed(post("/openapi/ad/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content(submitBody()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.data.adId")).longValue();
    }

    @Test
    void audit_管理员通过_状态ONLINE() throws Exception {
        long adId = submitAd();
        mockMvc.perform(post("/api/admin/ad/audit")
                        .header("Authorization", "Bearer " + login("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("ONLINE"));
    }

    @Test
    void audit_管理员驳回未填理由_返回40001() throws Exception {
        long adId = submitAd();
        mockMvc.perform(post("/api/admin/ad/audit")
                        .header("Authorization", "Bearer " + login("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void audit_用商家token_返回40301() throws Exception {
        long adId = submitAd();
        mockMvc.perform(post("/api/admin/ad/audit")
                        .header("Authorization", "Bearer " + login("advertiser1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":true}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void adPage_按状态AUDITING查询_全部为待审() throws Exception {
        long adId = submitAd();
        String json = mockMvc.perform(get("/api/admin/ad/page")
                        .header("Authorization", "Bearer " + login("admin"))
                        .param("status", "AUDITING").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();

        java.util.List<Number> ids = JsonPath.read(json, "$.data.records[*].id");
        org.junit.jupiter.api.Assertions.assertTrue(ids.stream().anyMatch(id -> id.longValue() == adId),
                "待审列表应包含刚提交的广告");
        java.util.List<String> statuses = JsonPath.read(json, "$.data.records[*].status");
        org.junit.jupiter.api.Assertions.assertTrue(statuses.stream().allMatch("AUDITING"::equals),
                "状态过滤应生效");
    }

    @Test
    void interest_管理员改标签_返回更新后的权重() throws Exception {
        String uid = "U100001";
        mockMvc.perform(put("/api/admin/interest/" + uid)
                        .header("Authorization", "Bearer " + login("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"op\":\"UPSERT\",\"tagType\":\"KEYWORD\",\"tagValue\":\"管理端维护\",\"weight\":42.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/admin/interest/" + uid)
                        .header("Authorization", "Bearer " + login("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags[?(@.tagValue=='管理端维护')].weight").value(42.5));
    }
}
