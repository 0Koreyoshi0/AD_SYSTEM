package com.adput.platform.identity;

import com.adput.common.sign.SignUtil;
import com.adput.platform.interest.mapper.UserInterestMapper;
import com.adput.platform.interest.model.UserInterest;
import com.adput.platform.support.AdDbTestSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 跨站账号绑定：把媒体站旧 UID 的 user_interest 合并进电商 UID。
 *
 * <p>绑定只是「认定是同一个人的画像」，只合并兴趣标签（权重取大），不动行为日志与档案。</p>
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class IdentityMergeTest extends AdDbTestSupport {

    private static final String NEWS_SECRET = "news_secret_dev_change_me";
    private static final String NEWS_SITE = "news";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserInterestMapper userInterestMapper;

    private String merge(String fromUid, String toUid) throws Exception {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String sign = SignUtil.sign(NEWS_SECRET, NEWS_SITE, "", ts, nonce);
        return mockMvc.perform(post("/openapi/identity/merge")
                        .header("X-Site-Code", NEWS_SITE)
                        .header("X-Ts", String.valueOf(ts))
                        .header("X-Nonce", nonce)
                        .header("X-Sign", sign)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fromUid\":\"" + fromUid + "\",\"toUid\":\"" + toUid + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void merge_旧uid兴趣合并到新uid_同标签权重取大() throws Exception {
        String fromUid = "U9" + System.nanoTime();
        String toUid = "U8" + System.nanoTime();
        LocalDateTime now = LocalDateTime.now();
        userInterestMapper.upsert(fromUid, "CATEGORY", "9", new BigDecimal("80"), now);
        userInterestMapper.upsert(fromUid, "KEYWORD", "家纺", new BigDecimal("60"), now);
        userInterestMapper.upsert(toUid, "KEYWORD", "家纺", new BigDecimal("70"), now);
        try {
            String json = merge(fromUid, toUid);
            assertNotNull(JsonPath.read(json, "$.data"), "merge 应返回结果");

            assertTrue(userInterestMapper.selectByUidTag(fromUid, "CATEGORY", "9") == null,
                    "旧 uid 的兴趣标签合并后应删除");
            UserInterest cat = userInterestMapper.selectByUidTag(toUid, "CATEGORY", "9");
            assertNotNull(cat, "旧 uid 独有的标签应搬到新 uid");
            assertEquals(0, new BigDecimal("80").compareTo(cat.getWeight()), "权重要照搬");
            UserInterest same = userInterestMapper.selectByUidTag(toUid, "KEYWORD", "家纺");
            assertEquals(0, new BigDecimal("70").compareTo(same.getWeight()), "同标签权重取大");
        } finally {
            userInterestMapper.deleteByUidTag(fromUid, "CATEGORY", "9");
            userInterestMapper.deleteByUidTag(fromUid, "KEYWORD", "家纺");
            userInterestMapper.deleteByUidTag(toUid, "CATEGORY", "9");
            userInterestMapper.deleteByUidTag(toUid, "KEYWORD", "家纺");
        }
    }

    @Test
    void merge_空参数_返回参数错误() throws Exception {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String sign = SignUtil.sign(NEWS_SECRET, NEWS_SITE, "", ts, nonce);
        mockMvc.perform(post("/openapi/identity/merge")
                        .header("X-Site-Code", NEWS_SITE)
                        .header("X-Ts", String.valueOf(ts))
                        .header("X-Nonce", nonce)
                        .header("X-Sign", sign)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fromUid\":\"\",\"toUid\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }
}
