package com.adput.platform.report;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 按天聚合的原始行（广告维度或站点维度）。 */
public class DailyAgg {

    private LocalDate statDate;
    private Long impressions;
    private Long clicks;
    private BigDecimal amount;

    public LocalDate getStatDate() { return statDate; }
    public void setStatDate(LocalDate statDate) { this.statDate = statDate; }
    public Long getImpressions() { return impressions; }
    public void setImpressions(Long impressions) { this.impressions = impressions; }
    public Long getClicks() { return clicks; }
    public void setClicks(Long clicks) { this.clicks = clicks; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
