package com.adput.platform.billing;

import com.adput.common.constant.BillingType;
import com.adput.common.constant.EventType;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 计费规则（纯函数）：
 * <ul>
 *   <li>CPM：按千次曝光计价，单次曝光 = 出价 / 1000；点击不计费</li>
 *   <li>CPC：按点击计价，单次点击 = 出价；曝光不计费</li>
 * </ul>
 * 一律保留 4 位小数（与 DECIMAL(12,4) 对齐），HALF_UP。
 */
public final class BillingCalculator {

    private static final int SCALE = 4;
    private static final BigDecimal THOUSAND = new BigDecimal("1000");

    private BillingCalculator() {
    }

    public static BigDecimal cost(BillingType billingType, BigDecimal bidPrice, EventType eventType) {
        if (billingType == null || bidPrice == null || eventType == null) {
            return BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        }
        if (billingType == BillingType.CPM && eventType == EventType.IMPRESSION) {
            return bidPrice.divide(THOUSAND, SCALE, RoundingMode.HALF_UP);
        }
        if (billingType == BillingType.CPC && eventType == EventType.CLICK) {
            return bidPrice.setScale(SCALE, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
