package com.adput.platform.report;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.common.sign.SignUtil;
import com.adput.platform.billing.AdEvent;
import com.adput.platform.billing.AdEventMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API-11 广告效果 / API-12 媒体日结单。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class ReportApiTest extends AdDbTestSupport {

    private static final String SITE = "mall";
    private static final String SECRET = "mall_secret_dev_change_me";

    private static final LocalDate STAT_DAY = LocalDate.of(2024, 6, 1);
    private static final LocalDate LATE_DAY = LocalDate.of(2024, 6, 2);
    private static final LocalDate SETTLE_DAY = LocalDate.of(2024, 6, 3);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdEventMapper adEventMapper;

    @Autowired
    private StatService statService;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    /** 固定日期会被历史运行污染，每次先清空这三天的数据，保证断言可重复。 */
    @org.junit.jupiter.api.BeforeEach
    void cleanFixedDays() {
        jdbc.update("DELETE FROM ad_event WHERE occurred_at >= ? AND occurred_at < ?",
                STAT_DAY.atStartOfDay(), SETTLE_DAY.plusDays(1).atStartOfDay());
        jdbc.update("DELETE FROM ad_stat_daily WHERE stat_date BETWEEN ? AND ?", STAT_DAY, SETTLE_DAY);
        jdbc.update("DELETE FROM settlement_daily WHERE stat_date BETWEEN ? AND ?", STAT_DAY, SETTLE_DAY);
    }

    private MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder builder) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        return builder.header("X-Site-Code", SITE)
                .header("X-Ts", String.valueOf(ts))
                .header("X-Nonce", nonce)
                .header("X-Sign", SignUtil.sign(SECRET, SITE, "", ts, nonce));
    }

    private void insertEvent(long adId, String siteCode, String type, String cost, LocalDateTime occurredAt) {
        AdEvent event = new AdEvent();
        event.setEventId("rep-" + UUID.randomUUID());
        event.setAdId(adId);
        event.setSlotId(1L);
        event.setUid("U100001");
        event.setEventType(type);
        event.setSiteCode(siteCode);
        event.setCost(new BigDecimal(cost));
        event.setOccurredAt(occurredAt);
        adEventMapper.insert(event);
    }

    @Test
    void stat_按日聚合_金额与事件合计一致() throws Exception {
        insertEvent(1L, "news", "IMPRESSION", "0.0125", STAT_DAY.atTime(9, 0));
        insertEvent(1L, "news", "IMPRESSION", "0.0125", STAT_DAY.atTime(10, 0));
        insertEvent(1L, "news", "CLICK", "0.0000", STAT_DAY.atTime(11, 0));

        String json = mockMvc.perform(signed(get("/openapi/stat/ad/1"))
                        .param("from", STAT_DAY.toString()).param("to", STAT_DAY.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();

        assertEquals(2, ((Number) JsonPath.read(json, "$.data.summary.impressions")).intValue());
        assertEquals(1, ((Number) JsonPath.read(json, "$.data.summary.clicks")).intValue());
        assertEquals(0, new BigDecimal("0.0250").compareTo(
                new BigDecimal(JsonPath.read(json, "$.data.summary.cost").toString())), "费用必须等于事件成本合计");
    }

    @Test
    void stat_缺失日期_补0() throws Exception {
        insertEvent(1L, "news", "IMPRESSION", "0.0125", STAT_DAY.atTime(15, 0));
        LocalDate from = STAT_DAY.minusDays(2);
        String json = mockMvc.perform(signed(get("/openapi/stat/ad/1"))
                        .param("from", from.toString()).param("to", STAT_DAY.toString()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        List<Integer> impressions = JsonPath.read(json, "$.data.daily[*].impressions");
        assertEquals(3, impressions.size(), "三天都要有数据行");
        assertEquals(0, impressions.get(0).intValue(), "没有事件的那天补 0，而不是缺行");
        assertEquals(1, impressions.get(2).intValue(), "有事件的那天照实返回");
    }

    @Test
    void stat_事件在23_59_59_归当天() throws Exception {
        insertEvent(1L, "news", "IMPRESSION", "0.0100", LATE_DAY.atTime(23, 59, 59));

        String json = mockMvc.perform(signed(get("/openapi/stat/ad/1"))
                        .param("from", LATE_DAY.toString()).param("to", LATE_DAY.toString()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertEquals(1, ((Number) JsonPath.read(json, "$.data.summary.impressions")).intValue(),
                "23:59:59 必须归入当天，不能漏到次日");
    }

    @Test
    void settlement_按媒体站点汇总() throws Exception {
        insertEvent(2L, "news", "IMPRESSION", "0.0100", SETTLE_DAY.atTime(8, 0));
        insertEvent(2L, "news", "IMPRESSION", "0.0100", SETTLE_DAY.atTime(9, 0));
        insertEvent(2L, "news", "CLICK", "0.5000", SETTLE_DAY.atTime(10, 0));
        statService.runFor(SETTLE_DAY);

        String json = mockMvc.perform(signed(get("/openapi/settlement/daily"))
                        .param("siteCode", "news")
                        .param("from", SETTLE_DAY.toString()).param("to", SETTLE_DAY.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();

        assertEquals(0, new BigDecimal("0.5200").compareTo(
                new BigDecimal(JsonPath.read(json, "$.data.total").toString())), "媒体日结 = 当天该站所有事件成本之和");
        List<String> dates = JsonPath.read(json, "$.data.records[*].statDate");
        assertTrue(dates.contains(SETTLE_DAY.toString()));
    }

    @Test
    void settlement_重跑同一天_不重复累加() throws Exception {
        insertEvent(2L, "news", "IMPRESSION", "0.0300", SETTLE_DAY.atTime(12, 0));
        statService.runFor(SETTLE_DAY);
        String first = mockMvc.perform(signed(get("/openapi/settlement/daily"))
                        .param("siteCode", "news")
                        .param("from", SETTLE_DAY.toString()).param("to", SETTLE_DAY.toString()))
                .andReturn().getResponse().getContentAsString();
        statService.runFor(SETTLE_DAY);
        String second = mockMvc.perform(signed(get("/openapi/settlement/daily"))
                        .param("siteCode", "news")
                        .param("from", SETTLE_DAY.toString()).param("to", SETTLE_DAY.toString()))
                .andReturn().getResponse().getContentAsString();

        assertEquals(new BigDecimal(JsonPath.read(first, "$.data.total").toString()),
                new BigDecimal(JsonPath.read(second, "$.data.total").toString()), "重跑日结不能把金额翻倍");
    }

    @Test
    void settlement_未知站点_返回40401() throws Exception {
        mockMvc.perform(signed(get("/openapi/settlement/daily")).param("siteCode", "no_such_site"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }
}
