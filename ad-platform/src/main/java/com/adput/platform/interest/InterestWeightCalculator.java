package com.adput.platform.interest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 兴趣权重的时间衰减：{@code w' = w * 2^(-Δt/168h) + α}，上限 100。
 *
 * <p>半衰期 168 小时（7 天）意味着一周不活跃，旧兴趣权重减半——广告主想要的是「最近想买什么」。</p>
 */
public final class InterestWeightCalculator {

    /** 半衰期小时数。 */
    public static final double HALF_LIFE_HOURS = 168.0d;
    private static final BigDecimal MAX_WEIGHT = new BigDecimal("100");

    private InterestWeightCalculator() {
    }

    public static BigDecimal calc(BigDecimal weight, LocalDateTime lastActiveAt, LocalDateTime now, BigDecimal alpha) {
        double base = weight == null ? 0d : weight.doubleValue();
        double decay = decayFactor(lastActiveAt, now);
        double increment = alpha == null ? 0d : alpha.doubleValue();
        double value = Math.min(base * decay + increment, MAX_WEIGHT.doubleValue());
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    /** 无历史活跃时间视为不衰减。 */
    static double decayFactor(LocalDateTime lastActiveAt, LocalDateTime now) {
        if (lastActiveAt == null || now == null || !now.isAfter(lastActiveAt)) {
            return 1.0d;
        }
        double hours = Duration.between(lastActiveAt, now).toMinutes() / 60.0d;
        return Math.pow(0.5d, hours / HALF_LIFE_HOURS);
    }
}
