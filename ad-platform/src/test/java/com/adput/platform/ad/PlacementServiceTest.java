package com.adput.platform.ad;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.AdTarget;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.support.SlotAssignmentProbe;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 投放应答规则（v1.1 §七）：广告主为每条广告设定「愿意投哪些广告位 + 给哪些人」。
 *
 * <p>硬约束：每条广告**每个站点至多 1 个广告位**；位必须存在且处于开放状态；
 * 规则变更不触发重新审核。</p>
 */
@Tag("db")
@SpringBootTest
class PlacementServiceTest extends AdDbTestSupport {

    private static final long MALL_MEMBER_ID = 2L;
    private static final long OPERATOR_ID = 2L;

    @Autowired
    private PlacementService placementService;

    @Autowired
    private AdMapper adMapper;

    @Autowired
    private AdSlotMapper adSlotMapper;

    @Autowired
    private javax.sql.DataSource dataSource;

    private Ad newAd(String status, long memberId) {
        Ad ad = new Ad();
        ad.setMemberId(memberId);
        ad.setAdvertiserId(OPERATOR_ID);
        ad.setTitle("投放规则测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/pl/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(new BigDecimal("9.00"));
        ad.setBudgetTotal(new BigDecimal("100.00"));
        ad.setBudgetRemaining(new BigDecimal("100.00"));
        ad.setScheduleStart(LocalDateTime.now().minusHours(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(3));
        ad.setTargetJson("{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}");
        ad.setStatus(status);
        ad.setImpressions(0L);
        ad.setClicks(0L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad;
    }

    private AdSlot newSlot(String siteCode, int status) {
        AdSlot slot = new AdSlot();
        slot.setMediaSiteId("news".equals(siteCode) ? 2L : 3L);
        slot.setSlotCode("test_slot_" + System.nanoTime());
        slot.setSlotName("测试广告位");
        slot.setPageType("home");
        slot.setForm("BANNER");
        slot.setBillingDefault("CPM");
        slot.setFloorPrice(BigDecimal.ZERO);
        slot.setStatus(status);
        adSlotMapper.insert(slot);
        return slot;
    }

    @Test
    void setPlacement_同站两个广告位_返回40002() {
        Ad ad = newAd("ONLINE", MALL_MEMBER_ID);
        try {
            BizException e = assertThrows(BizException.class,
                    () -> placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                            List.of("news_banner", "news_sidebar"), null));
            assertEquals(ErrorCode.BIZ_RULE, e.errorCode(), "同一站点只能选 1 个广告位");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void setPlacement_跨站两个广告位_保存成功() {
        Ad ad = newAd("ONLINE", MALL_MEMBER_ID);
        try {
            placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                    List.of("news_banner", "video_preroll"), null);
            Ad saved = adMapper.selectById(ad.getId());
            List<String> codes = SlotCodesParser.parse(saved.getSlotCodes());
            assertTrue(codes.contains("news_banner") && codes.contains("video_preroll"),
                    "跨站点位应全部保存，实际 " + codes);
            assertNotNull(saved.getPlacementAt(), "应记录规则变更时间");
            assertEquals(OPERATOR_ID, saved.getPlacementBy(), "应记录变更操作账号");
            assertEquals("ONLINE", saved.getStatus(), "规则变更不触发重新审核");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void setPlacement_广告位不存在_返回40401() {
        Ad ad = newAd("ONLINE", MALL_MEMBER_ID);
        try {
            BizException e = assertThrows(BizException.class,
                    () -> placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                            List.of("no_such_slot"), null));
            assertEquals(ErrorCode.NOT_FOUND, e.errorCode());
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void setPlacement_广告位已关闭_返回40002() {
        Ad ad = newAd("ONLINE", MALL_MEMBER_ID);
        AdSlot closed = newSlot("news", 0);
        try {
            BizException e = assertThrows(BizException.class,
                    () -> placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                            List.of(closed.getSlotCode()), null));
            assertEquals(ErrorCode.BIZ_RULE, e.errorCode(), "关闭的广告位不能被选为投放位置");
        } finally {
            adMapper.deleteById(ad.getId());
            adSlotMapper.deleteById(closed.getId());
        }
    }

    @Test
    void setPlacement_广告位列表为空_按自动分配保存() {
        Ad ad = newAd("ONLINE", MALL_MEMBER_ID);
        try {
            // 先手工配一个位，再清空：必须真的把 slot_codes 落成 NULL（updateById 忽略 null 会留旧值）
            placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                    List.of("news_banner"), null);
            placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                    List.of(), null);
            Ad saved = adMapper.selectById(ad.getId());
            assertNull(saved.getSlotCodes(),
                    "不选投放位 = 任意站点任意广告位，落库为空（由平台现场分配）");
            assertNotNull(saved.getPlacementAt(), "规则变更仍要记录时间");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void setPlacement_改回自动分配_释放旧绑定() {
        Ad ad = newAd("ONLINE", MALL_MEMBER_ID);
        SlotAssignmentProbe probe = new SlotAssignmentProbe(dataSource);
        probe.insertBinding(ad.getId(), 2L, "news_banner", "MATCH");
        try {
            placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID, List.of(), null);
            assertNull(probe.boundSlot(ad.getId(), 2L),
                    "投放规则变更后旧占位作废，下一次请求按新规则重新分配");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void setPlacement_广告还在审核中_返回40901() {
        Ad ad = newAd("AUDITING", MALL_MEMBER_ID);
        try {
            BizException e = assertThrows(BizException.class,
                    () -> placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                            List.of("news_banner"), null));
            assertEquals(ErrorCode.STATE_CONFLICT, e.errorCode(), "未通过审核的广告没有投放资格");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }

    @Test
    void setPlacement_广告不属于该会员_返回40301() {
        Ad foreign = newAd("ONLINE", 3L);
        try {
            BizException e = assertThrows(BizException.class,
                    () -> placementService.setPlacement(foreign.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                            List.of("news_banner"), null));
            assertEquals(ErrorCode.NO_PERMISSION, e.errorCode());
        } finally {
            adMapper.deleteById(foreign.getId());
        }
    }

    @Test
    void setPlacement_同时更新人群定向_落库到targetJson() {
        Ad ad = newAd("ONLINE", MALL_MEMBER_ID);
        try {
            AdTarget target = new AdTarget(List.of(6L), List.of("手机"), List.of("上海"), List.of(9, 10));
            placementService.setPlacement(ad.getId(), MALL_MEMBER_ID, OPERATOR_ID,
                    List.of("news_banner"), target);
            Ad saved = adMapper.selectById(ad.getId());
            assertTrue(saved.getTargetJson().contains("手机"), "人群定向应与投放位置一起保存");
        } finally {
            adMapper.deleteById(ad.getId());
        }
    }
}
