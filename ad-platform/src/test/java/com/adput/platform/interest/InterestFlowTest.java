package com.adput.platform.interest;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.common.sign.SignUtil;
import com.adput.platform.identity.mapper.UserProfileMapper;
import com.adput.platform.identity.model.UserProfile;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 行为上报 → 兴趣档案（API-03/04/05），请求带 mall 站点签名。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class InterestFlowTest extends AdDbTestSupport {

    private static final String MALL_SITE = "mall";
    private static final String MALL_SECRET = "mall_secret_dev_change_me";
    /**
     * 专用测试 UID：以前用 U100001（可能是真实演示账号），行为上报会把真实用户的
     * 兴趣权重与最近活跃时间改掉。专用 UID 由 {@link AdDbTestSupport} 按 id 清理。
     */
    private static final String UID = "U_INTEREST_FLOW_TEST";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserProfileMapper userProfileMapper;

    @BeforeEach
    void prepareUid() {
        if (userProfileMapper.selectByUid(UID) != null) {
            return;
        }
        UserProfile profile = new UserProfile();
        profile.setUid(UID);
        profile.setNickname("兴趣流转测试");
        profile.setSourceSite(MALL_SITE);
        profile.setLocalUserId("test-interest-flow");
        profile.setCreatedAt(LocalDateTime.now());
        userProfileMapper.insert(profile);
    }

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder, String siteCode,
                                                 String secret, String uid) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", siteCode)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, siteCode, uid, ts, nonce))
                .header("X-Uid", uid);
    }

    private String browseBody(String uid, String categoryName, String keywords, int staySeconds) {
        return browseBody(uid, "6", categoryName, keywords, staySeconds);
    }

    private String browseBody(String uid, String categoryId, String categoryName, String keywords, int staySeconds) {
        return "{\"siteCode\":\"mall\",\"uid\":\"" + uid + "\",\"itemId\":\"1\",\"itemName\":\"手机\","
                + "\"categoryId\":\"" + categoryId + "\",\"categoryName\":\"" + categoryName + "\","
                + "\"keywords\":\"" + keywords + "\",\"staySeconds\":" + staySeconds + ",\"eventTime\":null}";
    }

    /** 只比较类目标签：关键词标签的权重可能更高，拿 tags[0] 会误判。 */
    private static Number maxCategoryWeight(String json) {
        return maxCategoryWeight(json, "6");
    }

    private static Number maxCategoryWeight(String json, String categoryId) {
        java.util.List<Number> weights =
                JsonPath.read(json, "$.data.tags[?(@.tagType=='CATEGORY' && @.tagValue=='" + categoryId + "')].weight");
        return weights.stream().mapToDouble(Number::doubleValue).max().orElse(0d);
    }

    @Test
    void browse_同一商品两次_权重递增且不超过100() throws Exception {
        // 独占类目 ID：库里残留的种子/历史权重会把第一次就顶到 100，递增断言失效
        String categoryId = String.valueOf(800000L + System.nanoTime() % 90000L);
        mockMvc.perform(signed(post("/openapi/behavior/browse"), MALL_SITE, MALL_SECRET, UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(browseBody(UID, categoryId, "数码", "手机,耳机", 45)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.profileUpdated").value(true));

        String first = mockMvc.perform(signed(get("/openapi/interest/" + UID), MALL_SITE, MALL_SECRET, UID))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number weightAfterFirst = maxCategoryWeight(first, categoryId);

        mockMvc.perform(signed(post("/openapi/behavior/browse"), MALL_SITE, MALL_SECRET, UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(browseBody(UID, categoryId, "数码", "手机,耳机", 45)))
                .andExpect(status().isOk());

        String second = mockMvc.perform(signed(get("/openapi/interest/" + UID), MALL_SITE, MALL_SECRET, UID))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number weightAfterSecond = maxCategoryWeight(second, categoryId);

        assertTrue(weightAfterSecond.doubleValue() > weightAfterFirst.doubleValue(),
                "第二次行为应提升权重：" + weightAfterFirst + " → " + weightAfterSecond);
        assertTrue(weightAfterSecond.doubleValue() <= 100.0, "权重不得超过 100：" + weightAfterSecond);
    }

    @Test
    void browse_非法uid_返回40401() throws Exception {
        mockMvc.perform(signed(post("/openapi/behavior/browse"), MALL_SITE, MALL_SECRET, "U999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(browseBody("U999999", "数码", "手机", 10)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void putInterest_删除标签_下次查询不再出现() throws Exception {
        String body = "{\"op\":\"UPSERT\",\"tagType\":\"BRAND\",\"tagValue\":\"测试品牌\",\"weight\":66}";
        mockMvc.perform(signed(put("/openapi/interest/" + UID), MALL_SITE, MALL_SECRET, UID)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags[?(@.tagValue=='测试品牌')]").exists());

        String deleteBody = "{\"op\":\"DELETE\",\"tagType\":\"BRAND\",\"tagValue\":\"测试品牌\"}";
        String afterDelete = mockMvc.perform(signed(put("/openapi/interest/" + UID), MALL_SITE, MALL_SECRET, UID)
                        .contentType(MediaType.APPLICATION_JSON).content(deleteBody))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(!afterDelete.contains("测试品牌"), "删除后不应再出现该标签：" + afterDelete);
    }

    @Test
    void browse_无签名_返回40101() throws Exception {
        mockMvc.perform(post("/openapi/behavior/browse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(browseBody(UID, "数码", "手机", 10)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * 一次有效浏览（停留 ≥30s）的类目权重必须能越过 min-match=0.3：
     * match = max(类目权重/100, 关键词权重/100 × 0.8)，故类目权重需 ≥30。
     * 回归点：行为累加系数曾为 1.0（长停留 1.5），与 0.3 门槛差一个数量级以上，
     * 导致"浏览了某类商品，媒体站仍只出无关广告"，个性化在排序里永远翻不了盘。
     */
    @Test
    void browse_停留45秒一次_类目权重达到匹配门槛30() throws Exception {
        // 独占类目 ID：避免库里历史行为/种子权重把这门用例喂成「假通过」
        String categoryId = String.valueOf(900000L + System.nanoTime() % 90000L);
        mockMvc.perform(signed(post("/openapi/behavior/browse"), MALL_SITE, MALL_SECRET, UID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(browseBody(UID, categoryId, "家纺", "纯棉,四件套", 45)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        String json = mockMvc.perform(signed(get("/openapi/interest/" + UID), MALL_SITE, MALL_SECRET, UID))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number weight = maxCategoryWeight(json, categoryId);
        assertTrue(weight.doubleValue() >= 30d,
                "一次长停留浏览后类目权重应 ≥30（对应匹配门槛 0.3），实际 " + weight);
    }
}
