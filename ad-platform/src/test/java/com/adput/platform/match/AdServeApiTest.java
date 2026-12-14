package com.adput.platform.match;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.common.sign.SignUtil;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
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
class AdServeApiTest extends AdDbTestSupport {

    private static final String NEWS_SITE = "news";
    private static final String NEWS_SECRET = "news_secret_dev_change_me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

    @Autowired
    private AdSlotMapper adSlotMapper;

    /** 用例自建的广告用完即删，避免污染后续用例的候选池。 */
    @org.junit.jupiter.api.AfterEach
    void cleanUpTestAds() {
        adMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Ad>()
                .likeRight("title", "serve测试"));
    }

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", NEWS_SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(NEWS_SECRET, NEWS_SITE, "", ts, nonce));
    }

    private long createOnlineAd(String regions, String hours) {
        // 关键词 旗舰机 命中种子画像里的 KEYWORD 标签（0.68），保证定向路径相关性达标；
        // 只有「手机」的话 U100001 的画像里没有该标签，会掉到兜底路径
        return createAd("{\"categoryIds\":[6],\"keywords\":[\"手机\",\"旗舰机\"],\"regions\":" + regions
                + ",\"hours\":" + hours + "}", "news_banner");
    }

    private long createAd(String targetJson) {
        return createAd(targetJson, "news_banner");
    }

    private long createAd(String targetJson, String slotCode) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle("serve测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/serve/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(new BigDecimal("99999.99"));
        ad.setBudgetTotal(new BigDecimal("500.00"));
        ad.setBudgetRemaining(new BigDecimal("500.00"));
        ad.setScheduleStart(LocalDateTime.now().minusHours(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(1));
        ad.setTargetJson(targetJson);
        ad.setSlotCodes("[\"" + slotCode + "\"]");
        ad.setStatus("ONLINE");
        ad.setImpressions(10L);
        ad.setClicks(1L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad.getId();
    }

    @Test
    void serve_相关性低于门槛_不参投且走兜底() throws Exception {
        AdSlot slot = new AdSlot();
        slot.setMediaSiteId(2L);
        slot.setSlotCode("minmatch_" + System.nanoTime());
        slot.setSlotName("门槛测试位");
        slot.setPageType("home");
        slot.setForm("BANNER");
        slot.setBillingDefault("CPM");
        slot.setCapacity(5);
        slot.setFloorPrice(BigDecimal.ZERO);
        slot.setStatus(1);
        adSlotMapper.insert(slot);
        // 演示库里还有「默认任意位」的在线广告，会让「唯一候选」不成立：先把它们临时下线
        List<Ad> others = offlineOtherAds();
        // 定向到「类目 999 + 无关键词」：任何真实用户都命中不了 → 相关性 0.1 < 门槛 0.3
        long irrelevant = createAd("{\"categoryIds\":[999],\"keywords\":[],\"regions\":[],\"hours\":[]}",
                slot.getSlotCode());
        try {
            String json = mockMvc.perform(signed(get("/openapi/ad/serve"))
                            .param("slotCode", slot.getSlotCode()).param("uid", "U100001").param("topN", "50"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
            assertTrue((Boolean) JsonPath.read(json, "$.data.fallback"),
                    "唯一候选相关性不达标 → 不得进排序，直接走兜底，实际 " + json);
            assertTrue(ids.stream().allMatch(id -> id == (int) irrelevant),
                    "兜底只能从「配置了本位」的广告里挑，实际 " + ids);
        } finally {
            restoreAds(others);
            adMapper.deleteById(irrelevant);
            adSlotMapper.deleteById(slot.getId());
        }
    }

    @Test
    void serve_相关性达到门槛_参投() throws Exception {
        AdSlot slot = new AdSlot();
        slot.setMediaSiteId(2L);
        slot.setSlotCode("minmatch_ok_" + System.nanoTime());
        slot.setSlotName("门槛测试位");
        slot.setPageType("home");
        slot.setForm("BANNER");
        slot.setBillingDefault("CPM");
        slot.setCapacity(5);
        slot.setFloorPrice(BigDecimal.ZERO);
        slot.setStatus(1);
        adSlotMapper.insert(slot);
        // 演示库里的在线广告也会参投，先临时下线，保证本用例的候选唯一
        List<Ad> others = offlineOtherAds();
        // 无定向广告：match 固定 0.3，刚好达到门槛
        long candidate = createAd("{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}",
                slot.getSlotCode());
        try {
            String json = mockMvc.perform(signed(get("/openapi/ad/serve"))
                            .param("slotCode", slot.getSlotCode()).param("uid", "U100001"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
            assertFalse((Boolean) JsonPath.read(json, "$.data.fallback"), "达到门槛不应走兜底");
            assertTrue(ids.contains((int) candidate), "达到门槛的广告应被投放，实际 " + ids);
        } finally {
            restoreAds(others);
            adMapper.deleteById(candidate);
            adSlotMapper.deleteById(slot.getId());
        }
    }

    @Test
    void serve_地域命中才返回() throws Exception {
        List<Ad> others = offlineOtherAds();
        long tianjinAd = createOnlineAd("[\"天津\"]", "[]");
        try {
            // 带 uid 才走「召回 + 打分」的定向路径：未登录请求按可投池随机，断言不出确定性
            String hit = mockMvc.perform(signed(get("/openapi/ad/serve"))
                            .param("slotCode", "news_banner").param("uid", "U100001")
                            .param("region", "天津").param("topN", "50"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            List<Integer> hitIds = JsonPath.read(hit, "$.data.ads[*].adId");
            assertTrue(hitIds.contains((int) tianjinAd), "地域命中应返回该广告，实际 " + hitIds);

            String miss = mockMvc.perform(signed(get("/openapi/ad/serve"))
                            .param("slotCode", "news_banner").param("uid", "U100001")
                            .param("region", "北京").param("topN", "50"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            // v1.1：兜底会放宽人群匹配（本位合格池照常投放），所以只在「非兜底」时断言必须排除
            boolean missFallback = (Boolean) JsonPath.read(miss, "$.data.fallback");
            if (!missFallback) {
                List<Integer> missIds = JsonPath.read(miss, "$.data.ads[*].adId");
                assertFalse(missIds.contains((int) tianjinAd), "非兜底路径下地域不命中必须排除");
            }
        } finally {
            restoreAds(others);
            adMapper.deleteById(tianjinAd);
        }
    }

    @Test
    void serve_时段命中才返回() throws Exception {
        int targetHour = (LocalDateTime.now().getHour() + 2) % 24;
        List<Ad> others = offlineOtherAds();
        long adId = createOnlineAd("[]", "[" + targetHour + "]");
        try {
            // 同上：定向路径需要 uid，未登录是随机填位
            String hit = mockMvc.perform(signed(get("/openapi/ad/serve"))
                            .param("slotCode", "news_banner").param("uid", "U100001")
                            .param("hour", String.valueOf(targetHour)).param("topN", "50"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            List<Integer> hitIds = JsonPath.read(hit, "$.data.ads[*].adId");
            assertTrue(hitIds.contains((int) adId), "时段命中应返回，实际 " + hitIds);

            int otherHour = (targetHour + 1) % 24;
            String miss = mockMvc.perform(signed(get("/openapi/ad/serve"))
                            .param("slotCode", "news_banner").param("uid", "U100001")
                            .param("hour", String.valueOf(otherHour)).param("topN", "50"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            // v1.1：兜底会放宽人群匹配（可能在 ads 里返回它），所以只在「非兜底」时断言必须排除
            boolean fallback = (Boolean) JsonPath.read(miss, "$.data.fallback");
            if (!fallback) {
                List<Integer> missIds = JsonPath.read(miss, "$.data.ads[*].adId");
                assertFalse(missIds.contains((int) adId), "非兜底路径下时段不命中必须排除");
            }
        } finally {
            restoreAds(others);
            adMapper.deleteById(adId);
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

    @Test
    void serve_广告位未注册_返回40401() throws Exception {
        mockMvc.perform(signed(get("/openapi/ad/serve")).param("slotCode", "no_such_slot_code"))
                .andExpect(status().isNotFound())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.code").value(40401));
    }

    @Test
    void serve_位capacity为1_最多返回1条() throws Exception {
        createOnlineAd("[]", "[]");
        createOnlineAd("[]", "[]");
        String json = mockMvc.perform(signed(get("/openapi/ad/serve"))
                        .param("slotCode", "news_banner").param("topN", "10"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
        assertTrue(ids.size() <= 1, "capacity=1 的位每次最多 1 条，实际 " + ids.size());
    }

    @Test
    void serve_位capacity为3_最多返回3条() throws Exception {
        AdSlot slot = adSlotMapper.selectBySlotCode("news_banner");
        int original = slot.getCapacity() == null ? 1 : slot.getCapacity();
        AdSlot patch = new AdSlot();
        patch.setId(slot.getId());
        patch.setCapacity(3);
        adSlotMapper.updateById(patch);
        try {
            createOnlineAd("[]", "[]");
            createOnlineAd("[]", "[]");
            createOnlineAd("[]", "[]");
            String json = mockMvc.perform(signed(get("/openapi/ad/serve"))
                            .param("slotCode", "news_banner").param("topN", "10"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
            assertTrue(ids.size() <= 3, "capacity=3 的位每次最多 3 条，实际 " + ids.size());
            assertTrue(ids.size() >= 2, "候选足够时应尽量占满容量，实际 " + ids.size());
        } finally {
            AdSlot restore = new AdSlot();
            restore.setId(slot.getId());
            restore.setCapacity(original);
            adSlotMapper.updateById(restore);
        }
    }

    @Test
    void serve_广告位已关闭_返回fallback且不发广告() throws Exception {
        AdSlot slot = adSlotMapper.selectBySlotCode("news_banner");
        AdSlot closed = new AdSlot();
        closed.setId(slot.getId());
        closed.setStatus(0);
        adSlotMapper.updateById(closed);
        try {
            createOnlineAd("[]", "[]");
            String json = mockMvc.perform(signed(get("/openapi/ad/serve")).param("slotCode", "news_banner"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertTrue((Boolean) JsonPath.read(json, "$.data.fallback"), "关闭的位应走占位/兜底");
            List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
            assertTrue(ids.isEmpty(), "关闭的位不得返回任何广告，实际 " + ids);
        } finally {
            AdSlot open = new AdSlot();
            open.setId(slot.getId());
            open.setStatus(1);
            adSlotMapper.updateById(open);
        }
    }

    /** 临时把库里其它在线广告下线，返回快照用于恢复（隔离演示数据对「唯一候选」用例的干扰）。 */
    private List<Ad> offlineOtherAds() {
        List<Ad> others = new java.util.ArrayList<>();
        for (Ad ad : adMapper.selectList(null)) {
            if (!"OFFLINE".equals(ad.getStatus())) {
                others.add(ad);
                Ad patch = new Ad();
                patch.setId(ad.getId());
                patch.setStatus("OFFLINE");
                adMapper.updateById(patch);
            }
        }
        return others;
    }

    private void restoreAds(List<Ad> ads) {
        for (Ad ad : ads) {
            Ad patch = new Ad();
            patch.setId(ad.getId());
            patch.setStatus(ad.getStatus());
            adMapper.updateById(patch);
        }
    }
}
