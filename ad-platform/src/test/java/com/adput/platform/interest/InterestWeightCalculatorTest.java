package com.adput.platform.interest;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 权重衰减纯单测：不连库，跑得快。 */
class InterestWeightCalculatorTest {

    @Test
    void calc_168小时后_权重减半() {
        LocalDateTime now = LocalDateTime.of(2026, 1, 8, 0, 0);
        BigDecimal result = InterestWeightCalculator.calc(new BigDecimal("100"), now.minusHours(168), now, BigDecimal.ZERO);
        assertEquals(0, result.compareTo(new BigDecimal("50")), "一周不活跃权重应减半，实际 " + result);
    }

    @Test
    void calc_超过上限_截断到100() {
        LocalDateTime now = LocalDateTime.of(2026, 1, 8, 0, 0);
        BigDecimal result = InterestWeightCalculator.calc(new BigDecimal("100"), now, now, new BigDecimal("20"));
        assertEquals(0, result.compareTo(new BigDecimal("100")), "权重上限 100，实际 " + result);
    }

    @Test
    void calc_首次行为_等于alpha() {
        LocalDateTime now = LocalDateTime.of(2026, 1, 8, 0, 0);
        BigDecimal result = InterestWeightCalculator.calc(null, null, now, new BigDecimal("1.5"));
        assertEquals(0, result.compareTo(new BigDecimal("1.5")), "首次行为权重等于 α，实际 " + result);
    }
}
