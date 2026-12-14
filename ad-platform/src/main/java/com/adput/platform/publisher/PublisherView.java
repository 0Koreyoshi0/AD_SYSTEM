package com.adput.platform.publisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 媒体工作台视图（API-PB1 / API-PB3）。 */
public final class PublisherView {

    private PublisherView() {
    }

    /** 我的广告位：媒体只有启停权，容量与状态都要看得到。 */
    public record SlotItem(long slotId, String slotCode, String slotName, String form,
                           int capacity, int status) {
    }

    /** 分位分日数据：曝光、点击、CTR、未填充率。 */
    public record SlotStatRow(String slotCode, LocalDate statDate, long impressions, long clicks,
                              BigDecimal ctr, long requests, long unfilled, BigDecimal unfilledRate) {
    }

    /** API-PB3 响应：明细 + 汇总。 */
    public record StatView(long impressions, long clicks, BigDecimal ctr, long requests, long unfilled,
                           BigDecimal unfilledRate, List<SlotStatRow> rows) {
    }
}
