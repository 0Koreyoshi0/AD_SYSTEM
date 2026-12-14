package com.adput.platform.advertiser;

import java.math.BigDecimal;
import java.util.List;

/** 广告主工作台视图（API-PA1 / API-PA4）。 */
public final class AdvertiserView {

    private AdvertiserView() {
    }

    /** 我的广告列表项：状态、预算余额、投放位置一眼可见。 */
    public record AdItem(long adId, String title, String status, BigDecimal bidPrice,
                         BigDecimal budgetRemaining, List<String> slotCodes, String rejectReason) {
    }

    /** 按站点拆分的效果 + 该站点的流量应答情况。 */
    public record SiteStat(String siteCode, long impressions, long clicks, BigDecimal cost, BigDecimal ctr,
                           long invited, long decided, long unfilled) {
    }

    /** API-PA4：汇总 + 按站点明细。 */
    public record StatView(long impressions, long clicks, BigDecimal cost, BigDecimal ctr,
                           List<SiteStat> sites) {
    }
}
