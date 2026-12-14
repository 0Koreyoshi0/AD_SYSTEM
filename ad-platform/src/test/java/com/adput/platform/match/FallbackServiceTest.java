package com.adput.platform.match;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.common.dto.AdServeItem;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 兜底（v1.1 §九）：只能在「仍在投放」的广告池里挑，不得把已过期/预算耗尽的广告塞给媒体
 * （越权展示会带来不该有的曝光与扣费）。
 */
@Tag("db")
@SpringBootTest
class FallbackServiceTest extends AdDbTestSupport {

    @Autowired
    private FallbackService fallbackService;

    @Autowired
    private AdMapper adMapper;

    private Ad newAd(String status, BigDecimal bidPrice, BigDecimal budgetRemaining,
                     LocalDateTime start, LocalDateTime end) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle("兜底测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/fb/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(bidPrice);
        ad.setBudgetTotal(new BigDecimal("500.00"));
        ad.setBudgetRemaining(budgetRemaining);
        ad.setScheduleStart(start);
        ad.setScheduleEnd(end);
        ad.setTargetJson("{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}");
        ad.setSlotCodes("[\"news_banner\"]");
        ad.setStatus(status);
        ad.setImpressions(0L);
        ad.setClicks(0L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad;
    }

    private void deleteQuietly(Ad ad) {
        if (ad != null && ad.getId() != null) {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void pick_排期已结束的广告_不返回() {
        Ad expired = newAd("ONLINE", new BigDecimal("999.00"), new BigDecimal("500.00"),
                LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(9));
        try {
            List<AdServeItem> items = fallbackService.pick("news_banner", "U-FALLBACK", 200);
            assertFalse(items.stream().anyMatch(i -> i.adId() == expired.getId()),
                    "排期已结束的广告不能出现在兜底里");
        } finally {
            deleteQuietly(expired);
        }
    }

    @Test
    void pick_预算耗尽的广告_不返回() {
        Ad exhausted = newAd("ONLINE", new BigDecimal("888.00"), BigDecimal.ZERO,
                LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(1));
        try {
            List<AdServeItem> items = fallbackService.pick("news_banner", "U-FALLBACK", 200);
            assertFalse(items.stream().anyMatch(i -> i.adId() == exhausted.getId()),
                    "预算耗尽的广告不能出现在兜底里");
        } finally {
            deleteQuietly(exhausted);
        }
    }

    @Test
    void pick_按出价倒序_取前N条() {
        // 用独立位数隔离，避免库里其它用例的广告影响排序断言
        String slot = "fallback_order_" + System.nanoTime();
        Ad low = newAd("ONLINE", new BigDecimal("0.11"), new BigDecimal("500.00"),
                LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(1));
        Ad high = newAd("ONLINE", new BigDecimal("777.00"), new BigDecimal("500.00"),
                LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(1));
        for (Ad ad : List.of(low, high)) {
            adMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad>()
                    .set("slot_codes", "[\"" + slot + "\"]").eq("id", ad.getId()));
        }
        try {
            List<AdServeItem> items = fallbackService.pick(slot, "U-FALLBACK", 1);
            assertEquals(1, items.size(), "limit=1 时只返回 1 条");
            assertEquals(high.getId(), items.get(0).adId(), "兜底按出价倒序，出价最高者优先");
        } finally {
            deleteQuietly(low);
            deleteQuietly(high);
        }
    }

    @Test
    void pick_没配置本位的广告_进入可投池() {
        Ad unplaced = newAd("ONLINE", new BigDecimal("999.00"), new BigDecimal("500.00"),
                LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(1));
        for (Ad ad : List.of(unplaced)) {
            adMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Ad>()
                    .set("slot_codes", null).eq("id", ad.getId()));
        }
        try {
            List<AdServeItem> items = fallbackService.pick("news_banner", "U-FALLBACK", 200);
            assertTrue(items.stream().anyMatch(i -> i.adId() == unplaced.getId()),
                    "没选投放位 = 任意站点任意位，兜底池里必须有它（同站占位由绑定表挡）");
        } finally {
            deleteQuietly(unplaced);
        }
    }

    @Test
    void pick_池子里没有在投广告_返回空() {
        List<Ad> actives = adMapper.selectOnlineCandidates(LocalDateTime.now());
        java.util.List<LocalDateTime> originalEnds = new java.util.ArrayList<>();
        for (Ad ad : actives) {
            originalEnds.add(ad.getScheduleEnd());
            Ad patch = new Ad();
            patch.setId(ad.getId());
            patch.setScheduleEnd(LocalDateTime.now().minusDays(1));
            adMapper.updateById(patch);
        }
        try {
            List<AdServeItem> items = fallbackService.pick("news_banner", "U-FALLBACK", 3);
            assertTrue(items.isEmpty(), "没有在投广告时兜底返回空，由媒体站渲染占位素材");
        } finally {
            int i = 0;
            for (Ad ad : actives) {
                Ad patch = new Ad();
                patch.setId(ad.getId());
                patch.setScheduleEnd(originalEnds.get(i++));
                adMapper.updateById(patch);
            }
        }
    }
}
