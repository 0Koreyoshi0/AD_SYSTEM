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
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 会话级最近活跃：一次浏览就要能压过「权重更高但更久以前」的旧兴趣。
 *
 * <p>旧口径下一次长浏览只加 37.5，永远压不过两次累积出来的 75，
 * 用户会觉得「换兴趣不灵」。这里验证放大后的口径：最近活跃的标签直接抬到接近满分。</p>
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdServeRecentIntentTest extends AdDbTestSupport {

    private static final String NEWS_SITE = "news";

    private static final String NEWS_SECRET = "news_secret_dev_change_me";

    private static final long NEWS_SITE_ID = 2L;

    private static final String UID = "U_RECENT_INTENT_TEST";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

    @Autowired
    private AdSlotMapper adSlotMapper;

    @Autowired
    private UserInterestMapper userInterestMapper;

    @Autowired
    private InterestService interestService;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private com.adput.platform.identity.mapper.UserProfileMapper userProfileMapper;

    @Test
    void serve_最近浏览的新类目_一次即压过更久以前的高权重() throws Exception {
        ensureProfile();
        clearInterests();
        // 长期画像：类目 9（棉）75，40 分钟前活跃 → 已超出会话有效期，按 75 计
        userInterestMapper.upsert(UID, "CATEGORY", "9", new BigDecimal("75"),
                LocalDateTime.now().minusMinutes(40));
        AdSlot slot = newSlot();
        // 演示库还有别的在线广告会一起参投，先临时下线，保证候选只有本用例这两条
        List<Ad> others = offlineOtherAds();
        long cotton = newAd("类目9棉", 9, "9.0", slot.getSlotCode());
        long pan = newAd("类目8锅", 8, "8.0", slot.getSlotCode());
        SlotAssignmentProbe probe = new SlotAssignmentProbe(dataSource);
        probe.clearAll();
        try {
            String before = serve(slot.getSlotCode());
            assertFalse((Boolean) JsonPath.read(before, "$.data.fallback"), "长期画像应走定向路径，实际 " + before);
            assertEquals((int) cotton, ids(before).get(0), "长期画像应投放棉广告，实际 " + before);

            // 只浏览一次锅（长停留）
            probe.clearAll();
            interestService.applyBehavior(new BehaviorReportRequest(NEWS_SITE, UID, "35", "不粘炒锅",
                    "8", "厨房", "炒锅,厨房", 45, null));

            String after = serve(slot.getSlotCode());
            assertFalse((Boolean) JsonPath.read(after, "$.data.fallback"), "一次浏览后应走定向路径，实际 " + after);
            assertEquals((int) pan, ids(after).get(0), "一次浏览后应换成锅广告，实际 " + after);
        } finally {
            probe.clearAll();
            restoreAds(others);
            adMapper.deleteById(cotton);
            adMapper.deleteById(pan);
            adSlotMapper.deleteById(slot.getId());
            clearInterests();
        }
    }

    /** 专用测试 UID 需要先建档（跑完按 id 清理，不碰真实用户画像）。 */
    private void ensureProfile() {
        if (userProfileMapper.selectByUid(UID) != null) {
            return;
        }
        var profile = new com.adput.platform.identity.model.UserProfile();
        profile.setUid(UID);
        profile.setNickname("最近意图测试");
        profile.setSourceSite(NEWS_SITE);
        profile.setLocalUserId("test-recent-intent");
        profile.setCreatedAt(LocalDateTime.now());
        userProfileMapper.insert(profile);
    }

    private void clearInterests() {
        for (UserInterest row : userInterestMapper.selectTopByUid(UID, 100)) {
            userInterestMapper.deleteByUidTag(UID, row.getTagType(), row.getTagValue());
        }
    }

    /** 临时把库里其它在线广告下线，返回快照用于恢复。 */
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

    private AdSlot newSlot() {
        AdSlot slot = new AdSlot();
        slot.setMediaSiteId(NEWS_SITE_ID);
        slot.setSlotCode("recent_" + System.nanoTime());
        slot.setSlotName("最近意图测试位");
        slot.setPageType("home");
        slot.setForm("BANNER");
        slot.setBillingDefault("CPM");
        slot.setCapacity(5);
        slot.setFloorPrice(BigDecimal.ZERO);
        slot.setStatus(1);
        adSlotMapper.insert(slot);
        return slot;
    }

    private long newAd(String title, long categoryId, String bid, String slotCode) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle(title + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/recent/300/250");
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
