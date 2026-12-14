package com.adput.platform.audit;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 广告审核（API-07）与驳回重投。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AuditFlowTest extends AdDbTestSupport {

    private static final String MALL_SITE = "mall";
    private static final String MALL_SECRET = "mall_secret_dev_change_me";
    private static final String TARGET = "{\"categoryIds\":[6],\"keywords\":[\"手机\"],"
            + "\"regions\":[\"上海\"],\"hours\":[9,10]}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdAuditLogMapper adAuditLogMapper;

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", MALL_SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(MALL_SECRET, MALL_SITE, "", ts, nonce));
    }

    private String submitBody(Long adId, String bidPrice) {
        LocalDateTime start = LocalDateTime.now().minusHours(1);
        LocalDateTime end = LocalDateTime.now().plusDays(7);
        String adIdPart = adId == null ? "" : ",\"adId\":" + adId;
        return "{\"memberId\":2,\"advertiserId\":2,\"title\":\"审核测试" + System.nanoTime() + "\","
                + "\"creativeType\":\"IMAGE\",\"creativeUrl\":\"https://picsum.photos/seed/a/300/250\","
                + "\"landingUrl\":\"http://127.0.0.1:8080/product/1\",\"billingType\":\"CPM\","
                + "\"bidPrice\":" + bidPrice + ",\"budgetTotal\":400.00,"
                + "\"scheduleStart\":\"" + start + "\",\"scheduleEnd\":\"" + end + "\","
                + "\"target\":" + TARGET + adIdPart + "}";
    }

    private long submit(String bidPrice) throws Exception {
        String json = mockMvc.perform(signed(post("/openapi/ad/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content(submitBody(null, bidPrice)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.data.adId")).longValue();
    }

    @Test
    void audit_通过_状态ONLINE并写审核日志() throws Exception {
        long adId = submit("8.50");
        mockMvc.perform(signed(post("/openapi/ad/audit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":true,\"auditorId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("ONLINE"));

        assertEquals(1, adAuditLogMapper.selectByAdId(adId).size(), "应写入一条审核日志");
        assertEquals("PASS", adAuditLogMapper.selectByAdId(adId).get(0).getAction());
    }

    @Test
    void audit_驳回无理由_返回40001() throws Exception {
        long adId = submit("8.50");
        mockMvc.perform(signed(post("/openapi/ad/audit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":false,\"auditorId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void audit_重复审核_返回40901() throws Exception {
        long adId = submit("8.50");
        mockMvc.perform(signed(post("/openapi/ad/audit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":true,\"auditorId\":1}"))
                .andExpect(status().isOk());
        mockMvc.perform(signed(post("/openapi/ad/audit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":true,\"auditorId\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    void audit_驳回后修改重投_允许再次AUDITING() throws Exception {
        long adId = submit("8.50");
        mockMvc.perform(signed(post("/openapi/ad/audit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":false,\"reason\":\"素材不清晰\",\"auditorId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        mockMvc.perform(signed(post("/openapi/ad/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content(submitBody(adId, "9.90")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("AUDITING"));
    }

    @Test
    void 重投_未改动任何实质内容_返回40901() throws Exception {
        long adId = submit("8.50");
        mockMvc.perform(signed(post("/openapi/ad/audit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":" + adId + ",\"pass\":false,\"reason\":\"素材不清晰\",\"auditorId\":1}"))
                .andExpect(status().isOk());

        mockMvc.perform(signed(post("/openapi/ad/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content(submitBody(adId, "8.50")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }
}
