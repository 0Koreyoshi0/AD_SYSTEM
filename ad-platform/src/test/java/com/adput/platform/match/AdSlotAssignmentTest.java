package com.adput.platform.match;

import com.adput.common.sign.SignUtil;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.support.AdDbTestSupport;
import com.adput.platform.support.SlotAssignmentProbe;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 自动投放位（需求终稿 §2/§3）：不选投放位的广告由平台在请求时现场分配，
 * 核心不变式「同一条广告在同一个站点最多只占一个广告位」。
 *
 * <p>用例自建广告并临时冻结库里的其它在投广告（{@link #freezeOtherAds}），
 * 保证候选池只由本用例的广告组成；{@code finally} 里恢复，重复执行结果一致。</p>
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdSlotAssignmentTest extends AdDbTestSupport {

    private static final String NEWS_SITE = "news";
    private static final String NEWS_SECRET = "news_secret_dev_change_me";
    private static final String VIDEO_SITE = "video";
    private static final String VIDEO_SECRET = "video_secret_dev_change_me";
    private static final long NEWS_SITE_ID = 2L;
    private static final long VIDEO_SITE_ID = 3L;
    /** 能命中广告画像的 UID（种子数据里的数码控小林）。 */
    private static final String UID = "U100001";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

    @Autowired
    private AdSlotMapper adSlotMapper;

    @Autowired
    private DataSource dataSource;

    private SlotAssignmentProbe probe() {
        return new SlotAssignmentProbe(dataSource);
    }

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder, String siteCode,
                                                 String secret) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", siteCode)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(secret, siteCode, "", ts, nonce));
    }

    /** 不选投放位 = 任意站点任意广告位（slot_codes 为空）。 */
    private long newAutoAd(BigDecimal bidPrice, long impressions, long clicks) {
        return newAd(bidPrice, impressions, clicks, null);
    }

    /** 手工配置的广告：只按人工配置的位投放，不参与自动分配。 */
    private long newManualAd(String slotCode) {
        return newAd(new BigDecimal("900.00"), 0L, 0L, "[\"" + slotCode + "\"]");
    }

    private long newAd(BigDecimal bidPrice, long impressions, long clicks, String slotCodes) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle("自动位测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/assign/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(bidPrice);
        ad.setBudgetTotal(new BigDecimal("500.00"));
        ad.setBudgetRemaining(new BigDecimal("500.00"));
        ad.setScheduleStart(LocalDateTime.now().minusHours(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(1));
        // 无定向：match 固定 0.3，刚好达到门槛，排序只看出价与 CTR
        ad.setTargetJson("{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}");
        ad.setSlotCodes(slotCodes);
        ad.setStatus("ONLINE");
        ad.setImpressions(impressions);
        ad.setClicks(clicks);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad.getId();
    }

    private void patchAd(long adId, String status, BigDecimal budgetRemaining,
                         LocalDateTime scheduleStart, LocalDateTime scheduleEnd) {
        Ad patch = new Ad();
        patch.setId(adId);
        patch.setStatus(status);
        patch.setBudgetRemaining(budgetRemaining);
        patch.setScheduleStart(scheduleStart);
        patch.setScheduleEnd(scheduleEnd);
        adMapper.updateById(patch);
    }

    /**
     * 冻结库里其它在投广告（排期改到过去），让候选池只剩本用例的广告。
     *
     * @return 恢复动作，必须在 {@code finally} 里调用
     */
    private Runnable freezeOtherAds(long... keepIds) {
        List<Long> keep = new ArrayList<>();
        for (long id : keepIds) {
            keep.add(id);
        }
        Map<Long, LocalDateTime> originalEnds = new HashMap<>();
        for (Ad ad : adMapper.selectOnlineCandidates(LocalDateTime.now())) {
            if (keep.contains(ad.getId())) {
                continue;
            }
            originalEnds.put(ad.getId(), ad.getScheduleEnd());
            patchAd(ad.getId(), null, null, null, LocalDateTime.now().minusDays(1));
        }
        return () -> originalEnds.forEach((id, end) -> patchAd(id, null, null, null, end));
    }

    private String serve(String siteCode, String secret, String slotCode, String uid) throws Exception {
        return mockMvc.perform(signed(get("/openapi/ad/serve"), siteCode, secret)
                        .param("slotCode", slotCode)
                        .param("topN", "5")
                        .param("uid", uid == null ? "" : uid))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private List<Integer> adIds(String json) {
        List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
        return ids == null ? List.of() : ids;
    }

    private Long singleAdId(String json) {
        List<Integer> ids = adIds(json);
        return ids.isEmpty() ? null : ids.get(0).longValue();
    }

    private boolean fallback(String json) {
        return Boolean.TRUE.equals(JsonPath.read(json, "$.data.fallback"));
    }

    @Test
    void serve_广告已在本站另一位占位_跳过取下一名() throws Exception {
        long first = newAutoAd(new BigDecimal("500.00"), 0L, 0L);
        long second = newAutoAd(new BigDecimal("400.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(first, second);
        try {
            String banner = serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertEquals(first, singleAdId(banner),
                    "排序第一的广告应拿到横幅位，实际 " + adIds(banner));

            // 同一站点另一位：第一条已在本站占位，必须跳过它取第二名
            String sidebar = serve(NEWS_SITE, NEWS_SECRET, "news_sidebar", UID);
            assertEquals(second, singleAdId(sidebar),
                    "同站另一位必须跳过已占位的广告并取下一名，实际 " + adIds(sidebar));

            SlotAssignmentProbe probe = probe();
            assertEquals("news_banner", probe.boundSlot(first, NEWS_SITE_ID), "第一条应绑定横幅位");
            assertEquals("news_sidebar", probe.boundSlot(second, NEWS_SITE_ID), "第二条应绑定侧边栏位");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_仅一条匹配_兜底返回且跨站复用同一条() throws Exception {
        long only = newAutoAd(new BigDecimal("320.00"), 0L, 0L);
        // 相关性命中不了的定向：①定向候选为空，只能走②可投池兜底
        adMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad>()
                .set("target_json", "{\"categoryIds\":[999],\"keywords\":[],\"regions\":[],\"hours\":[]}")
                .eq("id", only));
        Runnable restore = freezeOtherAds(only);
        try {
            String banner = serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertTrue(fallback(banner), "定向候选为空时应标记兜底");
            assertEquals(only, singleAdId(banner), "兜底应从可投池返回那条唯一广告");

            SlotAssignmentProbe probe = probe();
            assertEquals("news_banner", probe.boundSlot(only, NEWS_SITE_ID), "兜底也要写绑定");

            // 同站另一位：它已在本站占位，可投池里也不能再出现
            String sidebar = serve(NEWS_SITE, NEWS_SECRET, "news_sidebar", UID);
            assertNull(singleAdId(sidebar), "同一条广告不得在本站第二个位出现，实际 " + adIds(sidebar));

            // 换一个站点可以复用（限制是「每站至多一位」）
            String video = serve(VIDEO_SITE, VIDEO_SECRET, "video_preroll", UID);
            assertEquals(only, singleAdId(video), "跨站点应复用同一条广告，实际 " + adIds(video));
            assertEquals("video_preroll", probe.boundSlot(only, VIDEO_SITE_ID), "跨站复用应写该站绑定");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_同一位重复请求_稳定返回同一条且不重复绑定() throws Exception {
        long winner = newAutoAd(new BigDecimal("700.00"), 0L, 0L);
        long other = newAutoAd(new BigDecimal("100.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(winner, other);
        try {
            Long first = singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID));
            Long second = singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID));
            Long third = singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID));
            assertEquals(winner, first, "第一次请求应返回出价最高的广告");
            assertEquals(first, second, "同一位重复请求应稳定返回同一条，实际 " + second);
            assertEquals(first, third, "同一位重复请求应稳定返回同一条，实际 " + third);
            assertEquals(1, probe().bindingCount(winner, NEWS_SITE_ID),
                    "重复请求不得重复插绑定（唯一键之外还要幂等）");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_未登录随机_多次请求不变式恒成立() throws Exception {
        long left = newAutoAd(new BigDecimal("210.00"), 0L, 0L);
        long right = newAutoAd(new BigDecimal("120.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(left, right);
        SlotAssignmentProbe probe = probe();
        try {
            List<String> slots = List.of("news_banner", "news_sidebar");
            int served = 0;
            for (int round = 0; round < 8; round++) {
                for (String slotCode : slots) {
                    Map<Long, String> before = probe.siteBindings(NEWS_SITE_ID);
                    String json = serve(NEWS_SITE, NEWS_SECRET, slotCode, null);
                    Long picked = singleAdId(json);
                    if (picked == null) {
                        continue;
                    }
                    served++;
                    String occupied = before.get(picked);
                    assertTrue(occupied == null || occupied.equals(slotCode),
                            "随机分配不得把已占本站其它位的广告再放到 " + slotCode
                                    + "（广告 " + picked + " 已占 " + occupied + "）");
                    assertEquals(slotCode, probe.boundSlot(picked, NEWS_SITE_ID),
                            "未登录随机也要写绑定，广告 " + picked);
                    assertTrue(probe.bindingCount(picked, NEWS_SITE_ID) <= 1,
                            "同一广告在同一站点最多只占一个位");
                }
            }
            assertTrue(served > 0, "可投池里有广告时未登录请求不应全场空位");
            assertTrue(probe.siteBindings(NEWS_SITE_ID).size() >= 1, "应至少留下一条绑定");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_广告下线_绑定被清() throws Exception {
        long adId = newAutoAd(new BigDecimal("180.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(adId);
        try {
            serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertEquals("news_banner", probe().boundSlot(adId, NEWS_SITE_ID), "前置条件：应已占位");

            patchAd(adId, "OFFLINE", null, null, null);

            String json = serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertNotEquals(Long.valueOf(adId), singleAdId(json), "已下线的广告不得再投");
            assertNull(probe().boundSlot(adId, NEWS_SITE_ID), "下线后必须释放占位");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_广告被驳回_绑定被清() throws Exception {
        long adId = newAutoAd(new BigDecimal("180.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(adId);
        try {
            serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertEquals("news_banner", probe().boundSlot(adId, NEWS_SITE_ID), "前置条件：应已占位");

            patchAd(adId, "REJECTED", null, null, null);

            serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertNull(probe().boundSlot(adId, NEWS_SITE_ID), "驳回后必须释放占位");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_预算耗尽_绑定被清() throws Exception {
        long adId = newAutoAd(new BigDecimal("180.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(adId);
        try {
            serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertEquals("news_banner", probe().boundSlot(adId, NEWS_SITE_ID), "前置条件：应已占位");

            patchAd(adId, null, BigDecimal.ZERO, null, null);

            serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertNull(probe().boundSlot(adId, NEWS_SITE_ID), "预算耗尽后必须释放占位");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_投放已过期_绑定被清() throws Exception {
        long adId = newAutoAd(new BigDecimal("180.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(adId);
        try {
            serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertEquals("news_banner", probe().boundSlot(adId, NEWS_SITE_ID), "前置条件：应已占位");

            patchAd(adId, null, null, LocalDateTime.now().minusDays(5), LocalDateTime.now().minusDays(2));

            serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertNull(probe().boundSlot(adId, NEWS_SITE_ID), "排期结束后必须释放占位");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_广告位被禁用_绑定被清() throws Exception {
        long adId = newAutoAd(new BigDecimal("180.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(adId);
        AdSlot slot = adSlotMapper.selectBySlotCode("news_banner");
        Integer originalStatus = slot.getStatus();
        try {
            serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertEquals("news_banner", probe().boundSlot(adId, NEWS_SITE_ID), "前置条件：应已占位");

            AdSlot closed = new AdSlot();
            closed.setId(slot.getId());
            closed.setStatus(0);
            adSlotMapper.updateById(closed);

            String json = serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertTrue(adIds(json).isEmpty(), "位关闭时不投任何广告，实际 " + adIds(json));
            assertNull(probe().boundSlot(adId, NEWS_SITE_ID), "位被禁用后必须释放占位");
        } finally {
            AdSlot reopen = new AdSlot();
            reopen.setId(slot.getId());
            reopen.setStatus(originalStatus);
            adSlotMapper.updateById(reopen);
            restore.run();
        }
    }

    @Test
    void serve_A站占位_不影响B站() throws Exception {
        long adId = newAutoAd(new BigDecimal("260.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(adId);
        try {
            assertEquals(adId, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID)),
                    "新闻站应能拿到这条广告");
            assertEquals(adId, singleAdId(serve(VIDEO_SITE, VIDEO_SECRET, "video_preroll", UID)),
                    "视频站不受新闻站占位影响，应复用同一条广告");

            SlotAssignmentProbe probe = probe();
            assertEquals("news_banner", probe.boundSlot(adId, NEWS_SITE_ID));
            assertEquals("video_preroll", probe.boundSlot(adId, VIDEO_SITE_ID));
            assertEquals(2, probe.bindingCount(adId), "跨站各一条绑定（每站至多一位）");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_手工配置广告_不参与自动分配且不写绑定() throws Exception {
        long manual = newManualAd("news_banner");
        Runnable restore = freezeOtherAds(manual);
        try {
            String banner = serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertEquals(manual, singleAdId(banner), "手工配置的广告仍按人工配置投");
            assertEquals(0, probe().bindingCount(manual), "手工配置的广告不写绑定表");

            String sidebar = serve(NEWS_SITE, NEWS_SECRET, "news_sidebar", UID);
            assertNull(singleAdId(sidebar), "未人工配置的位不得投它，实际 " + adIds(sidebar));
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_可投池为空_返回空且标记兜底() throws Exception {
        // 在投但预算耗尽：可投池为空，平台兜底创意未配置时返回空
        long broke = newAutoAd(new BigDecimal("330.00"), 0L, 0L);
        patchAd(broke, null, BigDecimal.ZERO, null, null);
        Runnable restore = freezeOtherAds(broke);
        try {
            String json = serve(NEWS_SITE, NEWS_SECRET, "news_banner", null);
            assertTrue(adIds(json).isEmpty(), "可投池为空时不得乱塞广告，实际 " + adIds(json));
            assertTrue(fallback(json), "空位应标记兜底，由媒体站渲染平台占位素材");
            String noUid = serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertTrue(adIds(noUid).isEmpty(), "有 uid 但池子空时同样返回空，实际 " + adIds(noUid));
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_未选投放位的广告_任意位都能被召回() throws Exception {
        long auto = newAutoAd(new BigDecimal("150.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(auto);
        try {
            assertEquals(auto, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID)),
                    "不选投放位的广告可以投任意站点的横幅位");
            // 换个站点与位（不限站点、不限位），仍应命中同一广告
            assertEquals(auto, singleAdId(serve(VIDEO_SITE, VIDEO_SECRET, "video_feed", UID)),
                    "不选投放位的广告可以投任意站点的任意位");
        } finally {
            restore.run();
        }
    }

    /** ②可投池兜底：定向候选耗尽时按出价/CTR 取第一条（不是按 id 随便抓一条）。 */
    @Test
    void serve_可投池兜底_出价高者优先() throws Exception {
        long cheap = newAutoAd(new BigDecimal("60.00"), 0L, 0L);
        long rich = newAutoAd(new BigDecimal("880.00"), 0L, 0L);
        // 定向命中不了：①定向候选为空，直接进②可投池兜底
        for (long adId : List.of(cheap, rich)) {
            adMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad>()
                    .set("target_json", "{\"categoryIds\":[999],\"keywords\":[],\"regions\":[],\"hours\":[]}")
                    .eq("id", adId));
        }
        Runnable restore = freezeOtherAds(cheap, rich);
        try {
            String json = serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID);
            assertTrue(fallback(json), "定向候选为空时应标记兜底");
            assertEquals(rich, singleAdId(json), "兜底应按出价倒序取第一条，实际 " + adIds(json));
            assertNotNull(probe().boundSlot(rich, NEWS_SITE_ID), "兜底命中也要写绑定");
            assertEquals(0, probe().bindingCount(cheap), "未被选中的广告不写绑定");
        } finally {
            restore.run();
        }
    }

    /** 每条广告每站只占一位：多次跨位请求后绑定表里每站每广告最多一行。 */
    @Test
    void serve_多次跨位请求_每站每广告最多一条绑定() throws Exception {
        long left = newAutoAd(new BigDecimal("410.00"), 0L, 0L);
        long right = newAutoAd(new BigDecimal("390.00"), 0L, 0L);
        Runnable restore = freezeOtherAds(left, right);
        try {
            for (String slotCode : Arrays.asList("news_banner", "news_sidebar", "news_banner", "news_sidebar")) {
                serve(NEWS_SITE, NEWS_SECRET, slotCode, UID);
            }
            SlotAssignmentProbe probe = probe();
            for (long adId : List.of(left, right)) {
                assertTrue(probe.bindingCount(adId, NEWS_SITE_ID) <= 1,
                        "广告 " + adId + " 在新闻站最多一条绑定");
            }
        } finally {
            restore.run();
        }
    }
}
