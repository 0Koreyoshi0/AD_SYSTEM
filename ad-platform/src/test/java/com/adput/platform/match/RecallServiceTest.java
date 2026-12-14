package com.adput.platform.match;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.common.dto.AdTarget;
import com.adput.platform.ad.TargetParser;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 召回（v1.1 §八：位校验 → 召回）：只召回「在本广告位配置过投放位置」的广告。
 *
 * <p>未配置投放位置的广告哪怕 ONLINE 也不得出现在任何广告位——这是投放范围的硬约束。</p>
 */
@Tag("db")
@SpringBootTest
class RecallServiceTest extends AdDbTestSupport {

    @Autowired
    private RecallService recallService;

    @Autowired
    private AdMapper adMapper;

    private Ad newAd(String status, List<String> slotCodes, String targetJson) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle("召回测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/rc/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(new BigDecimal("7.77"));
        ad.setBudgetTotal(new BigDecimal("200.00"));
        ad.setBudgetRemaining(new BigDecimal("200.00"));
        ad.setScheduleStart(LocalDateTime.now().minusHours(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(2));
        ad.setTargetJson(targetJson);
        ad.setSlotCodes(slotCodes == null ? null
                : com.adput.platform.ad.SlotCodesParser.toJson(slotCodes));
        ad.setStatus(status);
        ad.setImpressions(0L);
        ad.setClicks(0L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad;
    }

    private List<Long> recallIds(String slotCode) {
        return recallService.recall(slotCode, null, LocalDateTime.now(), null, null)
                .stream().map(AdCandidate::adId).toList();
    }

    @Test
    void recall_广告未配置本位_不返回() {
        Ad ad = newAd("ONLINE", List.of("news_sidebar"), "{\"categoryIds\":[],\"keywords\":[],"
                + "\"regions\":[],\"hours\":[]}");
        try {
            assertFalse(recallIds("news_banner").contains(ad.getId()),
                    "只投侧边栏的广告不能出现在横幅位");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void recall_完全没配置投放位置_不返回() {
        Ad ad = newAd("ONLINE", null, "{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}");
        try {
            assertFalse(recallIds("news_banner").contains(ad.getId()),
                    "没配置投放位置的广告（ONLINE）在任何位都不应出现");
            assertFalse(recallIds("news_sidebar").contains(ad.getId()),
                    "没配置投放位置的广告（ONLINE）在任何位都不应出现");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void recall_配置了本位_返回() {
        Ad ad = newAd("ONLINE", List.of("news_banner", "video_preroll"),
                "{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}");
        try {
            assertTrue(recallIds("news_banner").contains(ad.getId()), "配置了本位的广告应被召回");
            assertTrue(recallIds("video_preroll").contains(ad.getId()), "跨站点位也应被召回");
            assertFalse(recallIds("news_sidebar").contains(ad.getId()), "未配置的位不召回");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void recall_地域不命中_不返回() {
        Ad ad = newAd("ONLINE", List.of("news_banner"),
                "{\"categoryIds\":[],\"keywords\":[],\"regions\":[\"天津\"],\"hours\":[]}");
        try {
            List<Long> ids = recallService.recall("news_banner", null, LocalDateTime.now(), "北京", null)
                    .stream().map(AdCandidate::adId).toList();
            assertFalse(ids.contains(ad.getId()), "地域不命中的广告不应被召回");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }
}
