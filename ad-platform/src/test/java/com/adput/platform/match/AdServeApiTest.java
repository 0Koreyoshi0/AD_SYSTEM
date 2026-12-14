package com.adput.platform.match;

import com.adput.common.sign.SignUtil;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API-09 投放接口（召回 + 打分 + 兜底）。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdServeApiTest {

    private static final String NEWS_SITE = "news";
    private static final String NEWS_SECRET = "news_secret_dev_change_me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", NEWS_SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(NEWS_SECRET, NEWS_SITE, "", ts, nonce));
    }

    private long createOnlineAd(String regions, String hours) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle("投放测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/serve/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(new BigDecimal("9.99"));
        ad.setBudgetTotal(new BigDecimal("500.00"));
        ad.setBudgetRemaining(new BigDecimal("500.00"));
        ad.setScheduleStart(LocalDateTime.now().minusHours(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(1));
        ad.setTargetJson("{\"categoryIds\":[6],\"keywords\":[\"手机\"],\"regions\":" + regions
                + ",\"hours\":" + hours + "}");
        ad.setStatus("ONLINE");
        ad.setImpressions(10L);
        ad.setClicks(1L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad.getId();
    }

    @Test
    void serve_地域命中才返回() throws Exception {
        long tianjinAd = createOnlineAd("[\"天津\"]", "[]");

        String hit = mockMvc.perform(signed(get("/openapi/ad/serve"))
                        .param("slotCode", "news_banner").param("region", "天津").param("topN", "50"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> hitIds = JsonPath.read(hit, "$.data.ads[*].adId");
        assertTrue(hitIds.contains((int) tianjinAd), "地域命中应返回该广告");

        String miss = mockMvc.perform(signed(get("/openapi/ad/serve"))
                        .param("slotCode", "news_banner").param("region", "北京").param("topN", "50"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> missIds = JsonPath.read(miss, "$.data.ads[*].adId");
        assertFalse(missIds.contains((int) tianjinAd), "地域不命中必须排除");
    }

    @Test
    void serve_时段命中才返回() throws Exception {
        int targetHour = (LocalDateTime.now().getHour() + 2) % 24;
        long adId = createOnlineAd("[]", "[" + targetHour + "]");

        String hit = mockMvc.perform(signed(get("/openapi/ad/serve"))
                        .param("slotCode", "news_banner").param("hour", String.valueOf(targetHour)).param("topN", "50"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> hitIds = JsonPath.read(hit, "$.data.ads[*].adId");
        assertTrue(hitIds.contains((int) adId), "时段命中应返回");

        int otherHour = (targetHour + 1) % 24;
        String miss = mockMvc.perform(signed(get("/openapi/ad/serve"))
                        .param("slotCode", "news_banner").param("hour", String.valueOf(otherHour)).param("topN", "50"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // v1.1：兜底会放宽人群匹配（可能在 ads 里返回它），所以只在「非兜底」时断言必须排除
        boolean fallback = (Boolean) JsonPath.read(miss, "$.data.fallback");
        if (!fallback) {
            List<Integer> missIds = JsonPath.read(miss, "$.data.ads[*].adId");
            assertFalse(missIds.contains((int) adId), "非兜底路径下时段不命中必须排除");
        }
    }

    @Test
    void serve_返回数量不超过TopN() throws Exception {
        createOnlineAd("[]", "[]");
        String json = mockMvc.perform(signed(get("/openapi/ad/serve"))
                        .param("slotCode", "news_banner").param("topN", "1"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
        assertTrue(ids.size() <= 1, "TopN=1 时最多返回 1 条，实际 " + ids.size());
        assertFalse(((String) JsonPath.read(json, "$.data.requestId")).isEmpty(), "requestId 不应为空");
    }

    @Test
    void serve_全部错过排期_返回fallback且ads为空() throws Exception {
        List<Ad> actives = adMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Ad>().eq("status", "ONLINE"));
        List<Long> originalEnds = new java.util.ArrayList<>();
        List<LocalDateTime> ends = new java.util.ArrayList<>();
        for (Ad ad : actives) {
            originalEnds.add(ad.getId());
            ends.add(ad.getScheduleEnd());
            Ad patch = new Ad();
            patch.setId(ad.getId());
            patch.setScheduleEnd(LocalDateTime.now().minusDays(1));
            adMapper.updateById(patch);
        }
        try {
            String json = mockMvc.perform(signed(get("/openapi/ad/serve")).param("slotCode", "news_banner"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertEquals(0, ((Number) JsonPath.read(json, "$.code")).intValue());
            assertTrue((Boolean) JsonPath.read(json, "$.data.fallback"), "应走兜底");
            List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
            assertTrue(ids.isEmpty(), "v1.1：池子里没有在投广告时 ads 为空，由媒体站渲染占位素材，"
                    + "不得把过期广告塞进来（会越权展示并误扣费），实际 " + ids);
        } finally {
            for (int i = 0; i < originalEnds.size(); i++) {
                Ad patch = new Ad();
                patch.setId(originalEnds.get(i));
                patch.setScheduleEnd(ends.get(i));
                adMapper.updateById(patch);
            }
        }
    }

    @Test
    void serve_无签名_返回40101() throws Exception {
        mockMvc.perform(get("/openapi/ad/serve").param("slotCode", "news_banner"))
                .andExpect(status().isUnauthorized());
    }
}
