package com.adput.platform.match;

import com.adput.common.dto.BehaviorReportRequest;
import com.adput.common.sign.SignUtil;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.interest.InterestService;
import com.adput.platform.interest.mapper.UserInterestMapper;
import com.adput.platform.interest.model.UserInterest;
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
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 相关性分层：会话层（最近一次行为）> 长期层（长期画像命中）> 兜底池，层优先于分数。
 *
 * <p>长期权重都封顶 100 时，旧口径只能靠出价决胜——用户最近看的是家纺，却因为手机出价更高
 * 一直出手机。这里锁定新口径：会话层压过出价；同站第二个位再从长期层拿一条不同的。</p>
 *
 * <p><b>用独立测试 UID</b>：用例里的 upsert 会改兴趣权重与活跃时间，
 * 拿真实演示账号当载体就把人家画像改坏了；专用 UID 跑完由 {@link AdDbTestSupport} 按 id 清理。</p>
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdServeSessionTierTest extends AdDbTestSupport {

    private static final String NEWS_SITE = "news";

    private static final String NEWS_SECRET = "news_secret_dev_change_me";

    private static final long NEWS_SITE_ID = 2L;

    private static final String UID = "U_SESSION_TIER_TEST";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

    @Autowired
    private AdSlotMapper adSlotMapper;

    @Autowired
    private UserInterestMapper userInterestMapper;

    @Autowired
    private com.adput.platform.identity.mapper.UserProfileMapper userProfileMapper;

    @Autowired
    private InterestService interestService;

    @Autowired
    private DataSource dataSource;

    @Test
    void serve_会话层压过出价_同站第二位从长期层拿不同广告() throws Exception {
        ensureProfile();
        clearInterests();
        // 长期画像：手机(类目4) 与 家纺(类目9) 都是满分 100，且都在会话有效期之外
        userInterestMapper.upsert(UID, "CATEGORY", "4", new BigDecimal("100"), LocalDateTime.now().minusMinutes(40));
        userInterestMapper.upsert(UID, "CATEGORY", "9", new BigDecimal("100"), LocalDateTime.now().minusMinutes(40));
        AdSlot banner = newSlot("tier_banner_");
        AdSlot sidebar = newSlot("tier_sidebar_");
        List<Ad> others = offlineOtherAds();
        long cotton = newAd("类目9棉", 9, "9.0");
        long phone = newAd("类目4手机", 4, "12.5");
        SlotAssignmentProbe probe = new SlotAssignmentProbe(dataSource);
        probe.clearAll();
        try {
            // 会话已过期：只剩长期层，两条都是 1.0 → 出价高的手机赢
            String before = serve(banner.getSlotCode());
            assertFalse((Boolean) JsonPath.read(before, "$.data.fallback"), "长期画像应走定向路径，实际 " + before);
            assertEquals((int) phone, ids(before).get(0), "没有会话意图时应由出价决胜，实际 " + before);

            // 只浏览一次家纺（长停留）：家纺进入会话层，手机出价更高但不在会话层
            probe.clearAll();
            interestService.applyBehavior(new BehaviorReportRequest(NEWS_SITE, UID, "6", "全棉四件套",
                    "9", "家纺", "纯棉,家纺,四件套", 45, null));

            String first = serve(banner.getSlotCode());
            assertFalse((Boolean) JsonPath.read(first, "$.data.fallback"), "会话层应走定向路径，实际 " + first);
            assertEquals((int) cotton, ids(first).get(0), "会话层应压过出价更高的手机，实际 " + first);

            String second = serve(sidebar.getSlotCode());
            assertFalse((Boolean) JsonPath.read(second, "$.data.fallback"), "同站第二位应命中长期层，实际 " + second);
            assertEquals((int) phone, ids(second).get(0), "同站第二位应拿到不同的手机广告，实际 " + second);
        } finally {
            probe.clearAll();
            restoreAds(others);
            adMapper.deleteById(cotton);
            adMapper.deleteById(phone);
            adSlotMapper.deleteById(banner.getId());
            adSlotMapper.deleteById(sidebar.getId());
            clearInterests();
        }
    }

    /** 专用测试 UID 需要先建档，行为上报与投放才认它（跑完按 id 清理）。 */
    private void ensureProfile() {
        if (userProfileMapper.selectByUid(UID) != null) {
            return;
        }
        var profile = new com.adput.platform.identity.model.UserProfile();
        profile.setUid(UID);
        profile.setNickname("会话分层测试");
        profile.setSourceSite(NEWS_SITE);
        profile.setLocalUserId("test-session-tier");
        profile.setCreatedAt(LocalDateTime.now());
        userProfileMapper.insert(profile);
    }

    private void clearInterests() {
        for (UserInterest row : userInterestMapper.selectTopByUid(UID, 100)) {
            userInterestMapper.deleteByUidTag(UID, row.getTagType(), row.getTagValue());
        }
    }

    private List<Ad> offlineOtherAds() {
        List<Ad> others = new ArrayList<>();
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

    private String serve(String slotCode) throws Exception {
        return mockMvc.perform(signed(get("/openapi/ad/serve"))
                        .param("slotCode", slotCode).param("uid", UID).param("topN", "5"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private List<Integer> ids(String json) {
        return JsonPath.read(json, "$.data.ads[*].adId");
    }

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", NEWS_SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Uid", UID)
                .header("X-Sign", SignUtil.sign(NEWS_SECRET, NEWS_SITE, UID, ts, nonce));
    }

    private AdSlot newSlot(String prefix) {
        AdSlot slot = new AdSlot();
        slot.setMediaSiteId(NEWS_SITE_ID);
        slot.setSlotCode(prefix + System.nanoTime());
        slot.setSlotName("会话分层测试位");
        slot.setPageType("home");
        slot.setForm("BANNER");
        slot.setBillingDefault("CPM");
        slot.setCapacity(1);
        slot.setFloorPrice(BigDecimal.ZERO);
        slot.setStatus(1);
        adSlotMapper.insert(slot);
        return slot;
    }

    private long newAd(String title, long categoryId, String bid) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle(title + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/tier/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(new BigDecimal(bid));
        ad.setBudgetTotal(new BigDecimal("100"));
        ad.setBudgetRemaining(new BigDecimal("100"));
        ad.setScheduleStart(LocalDateTime.now().minusDays(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(30));
        ad.setTargetJson("{\"categoryIds\":[" + categoryId + "],\"keywords\":[],\"regions\":[],\"hours\":[]}");
        ad.setStatus("ONLINE");
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad.getId();
    }
}
