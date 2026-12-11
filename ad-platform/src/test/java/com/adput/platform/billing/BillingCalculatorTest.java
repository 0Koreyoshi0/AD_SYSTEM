package com.adput.platform.billing;

import com.adput.common.constant.BillingType;
import com.adput.common.constant.EventType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 计费规则纯单测。 */
class BillingCalculatorTest {

    @Test
    void cost_CPM出价12_5_单次曝光0_0125() {
        assertEquals(new BigDecimal("0.0125"),
                BillingCalculator.cost(BillingType.CPM, new BigDecimal("12.50"), EventType.IMPRESSION));
    }

    @Test
    void cost_CPC出价3_单次点击3() {
        assertEquals(new BigDecimal("3.0000"),
                BillingCalculator.cost(BillingType.CPC, new BigDecimal("3"), EventType.CLICK));
    }

    @Test
    void cost_CPM的点击_返回0() {
        assertEquals(new BigDecimal("0.0000"),
                BillingCalculator.cost(BillingType.CPM, new BigDecimal("12.50"), EventType.CLICK));
    }

    @Test
    void cost_CPC的曝光_返回0() {
        assertEquals(new BigDecimal("0.0000"),
                BillingCalculator.cost(BillingType.CPC, new BigDecimal("3"), EventType.IMPRESSION));
    }

    @Test
    void cost_空参数_返回0而不是抛异常() {
        assertEquals(new BigDecimal("0.0000"), BillingCalculator.cost(null, null, null));
    }
}
