package com.adput.platform.match;

import com.adput.common.sign.SignUtil;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.support.AdDbTestSupport;
import com.adput.platform.support.SlotAssignmentProbe;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 绑定按「用户 + 站点」维度（本轮改造）：
 *
 * <ul>
 *   <li>同一条广告对同一个用户在一站只占一位（核心不变式）；</li>
 *   <li>不同用户的绑定互不影响，各自拿到最匹配自己的广告；</li>
 *   <li>未登录走 ANON 键，同样受 TTL 与去重约束，且不会挡住登录用户；</li>
 *   <li>TTL 到期或行为上报后，绑定放出来重新决策。</li>
 * </ul>
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdSlotAssignmentUidTest extends AdDbTestSupport {

    private static final String NEWS_SITE = "news";
    private static final String NEWS_SECRET = "news_secret_dev_change_me";
    private static final String VIDEO_SITE = "video";
    private static final String VIDEO_SECRET = "video_secret_dev_change_me";
    private static final long NEWS_SITE_ID = 2L;
    private static final long VIDEO_SITE_ID = 3L;
    /** 种子数据里能命中画像的 UID。 */
    private static final String UID_A = "U100001";
    private static final String UID_B = "U100002";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private com.adput.platform.identity.mapper.UserProfileMapper userProfileMapper;

    private SlotAssignmentProbe probe() {
        return new SlotAssignmentProbe(dataSource);
    }

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder, String siteCode,
                                                 String secret, String uid) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", siteCode)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Uid", uid == null ? "" : uid)
                .header("X-Sign", SignUtil.sign(secret, siteCode, uid == null ? "" : uid, ts, nonce));
    }

    private long newAutoAd(BigDecimal bidPrice) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle("用户维度测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/uidassign/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(bidPrice);
        ad.setBudgetTotal(new BigDecimal("500.00"));
        ad.setBudgetRemaining(new BigDecimal("500.00"));
        ad.setScheduleStart(LocalDateTime.now().minusHours(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(1));
        // 无定向：match 固定 0.3 刚好达门槛，排序只看出价与 CTR
        ad.setTargetJson("{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}");
        ad.setSlotCodes(null);
        ad.setStatus("ONLINE");
        ad.setImpressions(0L);
        ad.setClicks(0L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad.getId();
    }

    private void patchEnd(long adId, LocalDateTime end) {
        Ad patch = new Ad();
        patch.setId(adId);
        patch.setScheduleEnd(end);
        adMapper.updateById(patch);
    }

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
            patchEnd(ad.getId(), LocalDateTime.now().minusDays(1));
        }
        return () -> originalEnds.forEach(this::patchEnd);
    }

    private String serve(String siteCode, String secret, String slotCode, String uid) throws Exception {
        return mockMvc.perform(signed(get("/openapi/ad/serve"), siteCode, secret, uid)
                        .param("slotCode", slotCode)
                        .param("topN", "5")
                        .param("uid", uid == null ? "" : uid))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private Long singleAdId(String json) {
        List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
        return ids == null || ids.isEmpty() ? null : ids.get(0).longValue();
    }

    @Test
    void serve_不同用户同站_各拿自己的排序结果互不挤占() throws Exception {
        long top = newAutoAd(new BigDecimal("500.00"));
        long second = newAutoAd(new BigDecimal("400.00"));
        Runnable restore = freezeOtherAds(top, second);
        try {
            assertEquals(top, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID_A)),
                    "用户 A 拿到出价最高的广告");

            // 关键：A 已在横幅位占了 top，B 在侧边栏位仍应拿到 top（各自独立）
            assertEquals(top, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_sidebar", UID_B)),
                    "用户 B 不受用户 A 的占位影响，应拿到同一条最匹配广告");

            SlotAssignmentProbe probe = probe();
            assertNotNull(probe.boundSlot(UID_A, top, NEWS_SITE_ID), "A 的绑定应存在");
            assertNotNull(probe.boundSlot(UID_B, top, NEWS_SITE_ID), "B 的绑定应存在");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_同一用户同站第二位_跳过已占广告() throws Exception {
        long top = newAutoAd(new BigDecimal("500.00"));
        long second = newAutoAd(new BigDecimal("400.00"));
        Runnable restore = freezeOtherAds(top, second);
        try {
            assertEquals(top, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID_A)));
            assertEquals(second, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_sidebar", UID_A)),
                    "同一用户同站第二位必须跳过已占位的广告");
            assertEquals(1, probe().bindingCount(top, NEWS_SITE_ID), "同一用户同站每广告至多一行");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_同一用户不同站点_可各占一位() throws Exception {
        long top = newAutoAd(new BigDecimal("500.00"));
        Runnable restore = freezeOtherAds(top);
        try {
            assertEquals(top, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID_A)));
            assertEquals(top, singleAdId(serve(VIDEO_SITE, VIDEO_SECRET, "video_preroll", UID_A)),
                    "换站点可以复用同一条广告");
            assertEquals(2, probe().bindingCount(top), "每站各一条绑定");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_匿名请求_按ANON去重且不挡登录用户() throws Exception {
        long top = newAutoAd(new BigDecimal("500.00"));
        long second = newAutoAd(new BigDecimal("400.00"));
        Runnable restore = freezeOtherAds(top, second);
        try {
            long anonBanner = singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", null));
            long anonSidebar = singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_sidebar", null));
            assertTrue(anonBanner != anonSidebar, "匿名请求在站内也不能重复占位");

            assertEquals(top, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_sidebar", UID_A)),
                    "登录用户不受 ANON 绑定影响");
            SlotAssignmentProbe probe = probe();
            assertNotNull(probe.boundSlot("ANON", anonBanner, NEWS_SITE_ID), "匿名请求应写 ANON 绑定");
            assertNotNull(probe.boundSlot("ANON", anonSidebar, NEWS_SITE_ID), "匿名第二位应写 ANON 绑定");
        } finally {
            restore.run();
        }
    }

    @Test
    void serve_绑定过期_重新按排序决策() throws Exception {
        long top = newAutoAd(new BigDecimal("500.00"));
        Runnable restore = freezeOtherAds(top);
        try {
            assertEquals(top, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_banner", UID_A)));
            probe().expire(UID_A, top);

            assertEquals(top, singleAdId(serve(NEWS_SITE, NEWS_SECRET, "news_sidebar", UID_A)),
                    "过期绑定不应再拦住该广告");
        } finally {
            restore.run();
        }
    }

    @Test
    void browse_行为上报后_清掉该用户的绑定() throws Exception {
        // 用独立测试 UID：行为上报会 upsert 兴趣标签，写真实演示账号就把人家画像改了
        String uid = "U_ASSIGN_BROWSE_TEST";
        ensureProfile(uid);
        long top = newAutoAd(new BigDecimal("500.00"));
        Runnable restore = freezeOtherAds(top);
        try {
            serve(NEWS_SITE, NEWS_SECRET, "news_banner", uid);
            assertEquals(1, probe().bindingCountOfUid(uid), "先确认有绑定");

            String body = "{\"siteCode\":\"mall\",\"uid\":\"" + uid + "\",\"itemId\":\"1\","
                    + "\"itemName\":\"测试商品\",\"categoryId\":\"8\",\"categoryName\":\"厨房\","
                    + "\"keywords\":\"不粘锅,炒锅\",\"staySeconds\":45,"
                    + "\"eventTime\":\"" + LocalDateTime.now() + "\"}";
            mockMvc.perform(signed(post("/openapi/behavior/browse"), "mall", "mall_secret_dev_change_me", uid)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk());

            assertEquals(0, probe().bindingCountOfUid(uid),
                    "行为上报后应清掉该用户绑定，让最近兴趣立即生效");
        } finally {
            restore.run();
        }
    }

    /** 为独立测试 UID 建档（跑完由 AdDbTestSupport 按 id 清理）。 */
    private void ensureProfile(String uid) {
        if (userProfileMapper.selectByUid(uid) != null) {
            return;
        }
        com.adput.platform.identity.model.UserProfile profile = new com.adput.platform.identity.model.UserProfile();
        profile.setUid(uid);
        profile.setNickname("绑定清除测试");
        profile.setSourceSite("news");
        profile.setLocalUserId("test-assign-browse");
        profile.setCreatedAt(LocalDateTime.now());
        userProfileMapper.insert(profile);
    }
}
