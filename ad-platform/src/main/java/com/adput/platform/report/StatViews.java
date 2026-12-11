package com.adput.platform.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 报表视图（API-11 / API-12 的响应体）。 */
public final class StatViews {

    private StatViews() {
    }

    /** 汇总：CTR 用百分比字符串，前端直接展示，避免除零。 */
    public record Summary(long impressions, long clicks, BigDecimal cost, BigDecimal ctr) {
    }

    /** 单日数据。 */
    public record Daily(LocalDate statDate, long impressions, long clicks, BigDecimal cost) {
    }

    /** API-11：广告效果。 */
    public record AdStatView(Summary summary, List<Daily> daily) {
    }

    /** 媒体单日分成。 */
    public record SettlementRecord(LocalDate statDate, long impressions, long clicks, BigDecimal revenue) {
    }

    /** API-12：媒体日结单。 */
    public record SettlementView(BigDecimal total, List<SettlementRecord> records) {
    }
}
