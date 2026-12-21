package com.adput.platform.interest;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 会话级「最近意图」放大：**最近一次行为上报**带出来的标签，按会话有效期抬到峰值，
 * 好让「刚看过的类目」立刻压过权重更高、但更久以前的旧兴趣。
 *
 * <p>为什么不用指数衰减：同一会话里两次行为相差几秒，衰减差不到 1 个点，
 * 会被出价/CTR 的差异吃掉，观感就是「换了兴趣没反应」。
 * 所以这里用「是不是最近一次上报」这种离散判断，语义上也更好讲：会话意图优先。</p>
 *
 * <ul>
 *   <li>最近一次上报的标签（时间戳相同，允差 1 秒）→ 抬到 {@link #PEAK}</li>
 *   <li>更早的标签 → 保持长期权重，不抬高也不压低</li>
 *   <li>最近一次上报已超过会话有效期 → 全部回到长期画像</li>
 * </ul>
 */
public final class RecencyWeights {

    /** 会话意图的峰值权重。 */
    public static final double PEAK = 100d;

    /** 同一次上报的标签时间戳允差（秒）。 */
    private static final long SAME_BURST_TOLERANCE_SECONDS = 1L;

    /**
     * 「更早一次上报」标签的时间梯度衰减：越久以前的活跃，权重打得折越多，
     * 让「最后浏览的」标签（峰值 100）能压过更早的高权重标签。
     *
     * <p>按距今小时数分档：3 小时内 ×0.85、12 小时内 ×0.7、48 小时内 ×0.55，
     * 超过 48 小时 ×0.4。会话窗口内、同一次上报的标签不受影响（仍是峰值 100）。</p>
     */
    private static final double RECENCY_NEAR_FACTOR = 0.85d;
    private static final double RECENCY_MID_FACTOR = 0.7d;
    private static final double RECENCY_SOFT_FACTOR = 0.55d;
    private static final double RECENCY_FAR_FACTOR = 0.4d;
    private static final double RECENCY_NEAR_HOURS = 3d;
    private static final double RECENCY_MID_HOURS = 12d;
    private static final double RECENCY_SOFT_HOURS = 48d;

    private RecencyWeights() {
    }

    /**
     * @param longTermWeight 长期画像权重
     * @param lastActiveAt   该标签最近一次活跃时间
     * @param latestActiveAt 该用户最近一次行为上报时间（所有标签里的最大值）
     * @param now            当前时间
     * @param windowMinutes  会话有效期（分钟），超过就整体回落到长期画像
     */
    public static double amplify(double longTermWeight, LocalDateTime lastActiveAt, LocalDateTime latestActiveAt,
                                 LocalDateTime now, double windowMinutes) {
        if (!inBurst(lastActiveAt, latestActiveAt, now, windowMinutes)) {
            return longTermWeight * recencyFactor(lastActiveAt, now);
        }
        return Math.max(longTermWeight, PEAK);
    }

    /**
     * 时间梯度因子：距现在越久，打折扣越多（{@link #RECENCY_FAR_FACTOR} ~ 1.0）。
     * 时间缺失或时间在未来 → 1.0（不衰减）。
     */
    static double recencyFactor(LocalDateTime lastActiveAt, LocalDateTime now) {
        if (lastActiveAt == null || now == null || !now.isAfter(lastActiveAt)) {
            return 1.0d;
        }
        double hours = Duration.between(lastActiveAt, now).toMinutes() / 60.0d;
        if (hours <= RECENCY_NEAR_HOURS) {
            return RECENCY_NEAR_FACTOR;
        }
        if (hours <= RECENCY_MID_HOURS) {
            return RECENCY_MID_FACTOR;
        }
        if (hours <= RECENCY_SOFT_HOURS) {
            return RECENCY_SOFT_FACTOR;
        }
        return RECENCY_FAR_FACTOR;
    }

    /**
     * 该标签是否属于「最近一次行为上报」（与 {@link #amplify} 同一套判定）。
     * 投放做相关性分层时用它挑出会话标签。
     */
    public static boolean inBurst(LocalDateTime lastActiveAt, LocalDateTime latestActiveAt,
                                  LocalDateTime now, double windowMinutes) {
        if (latestActiveAt == null || lastActiveAt == null || now == null) {
            return false;
        }
        if (windowMinutes < 0 || Duration.between(latestActiveAt, now).getSeconds() > windowMinutes * 60) {
            return false;
        }
        return Math.abs(Duration.between(lastActiveAt, latestActiveAt).getSeconds()) <= SAME_BURST_TOLERANCE_SECONDS;
    }
}
