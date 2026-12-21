package com.adput.platform.interest;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 最近意图放大：只抬高「最近一次上报」的标签，会话过期回落到长期画像。 */
class RecencyWeightsTest {

    private static final double WINDOW = 30d;

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Test
    void amplify_最近一次上报的标签_抬到峰值() {
        assertEquals(100d, RecencyWeights.amplify(37.5, NOW.minusMinutes(2), NOW.minusMinutes(2), NOW, WINDOW), 0.01);
    }

    @Test
    void amplify_更早一次上报的标签_按时间梯度衰减() {
        // 更早一次的标签（5 分钟前，在 3 小时档）按 0.85 衰减：75 × 0.85 = 63.75
        assertEquals(63.75, RecencyWeights.amplify(75, NOW.minusMinutes(5), NOW.minusMinutes(2), NOW, WINDOW), 0.01);
    }

    @Test
    void amplify_会话超过有效期_仍按时间梯度衰减() {
        // 会话窗口（30 分钟）已过，40 分钟前仍属「3 小时内」档：37.5 × 0.85 = 31.875
        assertEquals(31.875, RecencyWeights.amplify(37.5, NOW.minusMinutes(40), NOW.minusMinutes(40), NOW, WINDOW), 0.01);
    }

    @Test
    void amplify_长期已经满分_保持不变() {
        assertEquals(100d, RecencyWeights.amplify(100, NOW.minusMinutes(2), NOW.minusMinutes(2), NOW, WINDOW), 0.01);
    }

    @Test
    void amplify_同一秒内的标签_视为同一次上报() {
        assertEquals(100d, RecencyWeights.amplify(37.5, NOW.minusSeconds(1), NOW, NOW, WINDOW), 0.01);
        // 3 秒前不算同一次上报，不属于 burst 峰值；按时间梯度衰减（37.5 × 0.85 = 31.875）
        assertEquals(31.875, RecencyWeights.amplify(37.5, NOW.minusSeconds(3), NOW, NOW, WINDOW), 0.01);
    }

    @Test
    void inBurst_最近一次上报的标签_属于会话() {
        assertEquals(true, RecencyWeights.inBurst(NOW.minusMinutes(2), NOW.minusMinutes(2), NOW, WINDOW));
        assertEquals(true, RecencyWeights.inBurst(NOW.minusSeconds(1), NOW, NOW, WINDOW));
    }

    @Test
    void inBurst_更早一次或已过期_不属于会话() {
        assertEquals(false, RecencyWeights.inBurst(NOW.minusMinutes(5), NOW.minusMinutes(2), NOW, WINDOW));
        assertEquals(false, RecencyWeights.inBurst(NOW.minusMinutes(40), NOW.minusMinutes(40), NOW, WINDOW));
        assertEquals(false, RecencyWeights.inBurst(null, NOW, NOW, WINDOW));
    }

    // ---- 时间梯度：越近活跃的标签，长期权重放大得越多（最后浏览的权重更强）----

    @Test
    void amplify_更早的标签_按距今天数衰减_最近的高于更早的() {
        // 30 分钟前与几小时前都属于「更早一次」，但越近的标签权重应越大（衰减越少）
        double near = RecencyWeights.amplify(50, NOW.minusMinutes(30), NOW.minusMinutes(2), NOW, WINDOW);
        double far = RecencyWeights.amplify(50, NOW.minusHours(8), NOW.minusMinutes(2), NOW, WINDOW);
        assertTrue(near > far, "更近活跃的标签权重应高于更早的：" + near + " vs " + far);
    }

    @Test
    void amplify_会话过期后_最近活跃的标签仍高于更早的() {
        // 会话窗口（30 分钟）已经过期：都回落长期画像，但近的仍比远的权重高
        double near = RecencyWeights.amplify(40, NOW.minusHours(2), NOW.minusHours(2), NOW, WINDOW);
        double far = RecencyWeights.amplify(40, NOW.minusHours(30), NOW.minusHours(30), NOW, WINDOW);
        assertTrue(near > far, "会话过期后，最近活跃的标签应仍有更高权重：" + near + " vs " + far);
    }

    @Test
    void amplify_时间梯度的放大有上限_不超过满分() {
        double amplified = RecencyWeights.amplify(90, NOW.minusHours(3), NOW.minusHours(2), NOW, WINDOW);
        assertTrue(amplified <= 100d, "放大后不得超过满分：" + amplified);
    }
}
