package com.adput.news.revenue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 收益视图。
 *
 * @param stale 平台不可达时为 true（返回的是上一次缓存或空数据）
 */
public record RevenueView(BigDecimal total, List<Record> records, boolean stale) {

    /** 单日收益。 */
    public record Record(LocalDate statDate, long impressions, long clicks, BigDecimal revenue) {
    }
}
