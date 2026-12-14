package com.adput.platform.ad;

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

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 广告位注册（API-08）。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdSlotTest extends AdDbTestSupport {

    private static final String NEWS_SITE = "news";
    private static final String NEWS_SECRET = "news_secret_dev_change_me";

    @Autowired
    private MockMvc mockMvc;

    private String registerBody(String slotCode) {
        return "{\"siteCode\":\"news\",\"slotCode\":\"" + slotCode + "\",\"pageType\":\"detail\","
                + "\"form\":\"BANNER\",\"width\":300,\"height\":250,\"billingDefault\":\"CPM\",\"floorPrice\":2.5}";
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder signed(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", NEWS_SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(NEWS_SECRET, NEWS_SITE, "", ts, nonce));
    }

    @Test
    void slotRegister_成功_返回slotId() throws Exception {
        String slotCode = "news_test_" + (System.currentTimeMillis() % 100000);
        String json = mockMvc.perform(signed(post("/openapi/slot/register"))
                        .contentType(MediaType.APPLICATION_JSON).content(registerBody(slotCode)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        assertTrue(((Number) JsonPath.read(json, "$.data.slotId")).longValue() > 0);
    }

    @Test
    void slotRegister_重复slotCode_返回40901() throws Exception {
        String slotCode = "news_dup_" + (System.currentTimeMillis() % 100000);
        mockMvc.perform(signed(post("/openapi/slot/register"))
                        .contentType(MediaType.APPLICATION_JSON).content(registerBody(slotCode)))
                .andExpect(status().isOk());
        mockMvc.perform(signed(post("/openapi/slot/register"))
                        .contentType(MediaType.APPLICATION_JSON).content(registerBody(slotCode)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    void slotRegister_站点未注册_返回40401() throws Exception {
        String body = "{\"siteCode\":\"nosuchsite\",\"slotCode\":\"x_1\",\"pageType\":\"home\","
                + "\"form\":\"BANNER\",\"width\":100,\"height\":100}";
        mockMvc.perform(signed(post("/openapi/slot/register")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }
}
