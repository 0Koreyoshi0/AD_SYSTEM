package com.adput.platform.identity;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 平台身份中心集成测试：/openapi/** 必须先过签名拦截器，再签发/校验跨站身份。
 * 依赖已初始化的 ad_platform 库（任务 3 的种子数据）。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class IdentityApiTest extends AdDbTestSupport {

    private static final String PLATFORM_SECRET = "platform_secret_dev_change_me";

    @Autowired
    private MockMvc mockMvc;

    private static String issueBody(String siteCode, String localUserId) {
        return "{\"siteCode\":\"" + siteCode + "\",\"localUserId\":\"" + localUserId
                + "\",\"localUserName\":\"demo\"}";
    }

    private static String verifyBody(String siteCode, String uid) {
        return "{\"siteCode\":\"" + siteCode + "\",\"uid\":\"" + uid + "\"}";
    }

    @Test
    void issue_同一站点同一本地用户_返回同一uid() throws Exception {
        long ts = System.currentTimeMillis();
        String nonce1 = UUID.randomUUID().toString();
        String sign1 = SignUtil.sign(PLATFORM_SECRET, "platform", "", ts, nonce1);
        String first = mockMvc.perform(post("/openapi/identity/issue")
                        .header("X-Site-Code", "platform")
                        .header("X-Ts", String.valueOf(ts))
                        .header("X-Nonce", nonce1)
                        .header("X-Sign", sign1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody("mall", "local-A")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();

        String uid1 = JsonPath.read(first, "$.data.uid");
        assertNotNull(uid1);
        assertFalse(uid1.isBlank(), "uid 不应为空");
        assertNotNull(JsonPath.read(first, "$.data.ticket"));

        long ts2 = System.currentTimeMillis();
        String nonce2 = UUID.randomUUID().toString();
        String sign2 = SignUtil.sign(PLATFORM_SECRET, "platform", "", ts2, nonce2);
        String second = mockMvc.perform(post("/openapi/identity/issue")
                        .header("X-Site-Code", "platform")
                        .header("X-Ts", String.valueOf(ts2))
                        .header("X-Nonce", nonce2)
                        .header("X-Sign", sign2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody("mall", "local-A")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();

        String uid2 = JsonPath.read(second, "$.data.uid");
        assertEquals(uid1, uid2, "同一 (siteCode, localUserId) 必须永远映射到同一 UID");
    }

    @Test
    void issue_密钥错误_返回40103() throws Exception {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String badSign = SignUtil.sign("wrong-secret", "platform", "", ts, nonce);
        mockMvc.perform(post("/openapi/identity/issue")
                        .header("X-Site-Code", "platform")
                        .header("X-Ts", String.valueOf(ts))
                        .header("X-Nonce", nonce)
                        .header("X-Sign", badSign)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody("mall", "local-A")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void openapi_缺少签名头_返回40101() throws Exception {
        mockMvc.perform(post("/openapi/identity/issue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody("mall", "local-A")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void openapi_时间戳超窗_返回40102() throws Exception {
        long staleTs = System.currentTimeMillis() - (SignUtil.WINDOW_MS + 60_000L);
        String nonce = UUID.randomUUID().toString();
        String sign = SignUtil.sign(PLATFORM_SECRET, "platform", "", staleTs, nonce);
        mockMvc.perform(post("/openapi/identity/issue")
                        .header("X-Site-Code", "platform")
                        .header("X-Ts", String.valueOf(staleTs))
                        .header("X-Nonce", nonce)
                        .header("X-Sign", sign)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody("mall", "local-A")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40102));
    }

    @Test
    void openapi_同一nonce重放_返回42901() throws Exception {
        long ts = System.currentTimeMillis();
        String nonce = "replay-" + UUID.randomUUID();
        String sign = SignUtil.sign(PLATFORM_SECRET, "platform", "", ts, nonce);

        mockMvc.perform(post("/openapi/identity/issue")
                        .header("X-Site-Code", "platform")
                        .header("X-Ts", String.valueOf(ts))
                        .header("X-Nonce", nonce)
                        .header("X-Sign", sign)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody("mall", "local-replay")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(post("/openapi/identity/issue")
                        .header("X-Site-Code", "platform")
                        .header("X-Ts", String.valueOf(ts))
                        .header("X-Nonce", nonce)
                        .header("X-Sign", sign)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody("mall", "local-replay")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(42901));
    }

    @Test
    void verify_正确票据_返回validTrue() throws Exception {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String sign = SignUtil.sign(PLATFORM_SECRET, "platform", "U100001", ts, nonce);
        mockMvc.perform(post("/openapi/identity/verify")
                        .header("X-Site-Code", "platform")
                        .header("X-Ts", String.valueOf(ts))
                        .header("X-Nonce", nonce)
                        .header("X-Uid", "U100001")
                        .header("X-Sign", sign)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody("mall", "U100001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.uid").value("U100001"));
    }

    @Test
    void verify_不存在的uid_返回validFalse() throws Exception {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String sign = SignUtil.sign(PLATFORM_SECRET, "platform", "", ts, nonce);
        mockMvc.perform(post("/openapi/identity/verify")
                        .header("X-Site-Code", "platform")
                        .header("X-Ts", String.valueOf(ts))
                        .header("X-Nonce", nonce)
                        .header("X-Sign", sign)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody("mall", "U999999")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.valid").value(false));
    }
}
