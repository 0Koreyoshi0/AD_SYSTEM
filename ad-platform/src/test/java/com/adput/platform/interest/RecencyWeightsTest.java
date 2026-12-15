package com.adput.platform.interest;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 最近意图放大：只抬高「最近一次上报」的标签，会话过期回落到长期画像。 */
class RecencyWeightsTest {

    private static final double WINDOW = 30d;

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Test
    void amplify_最近一次上报的标签_抬到峰值() {
        assertEquals(100d, RecencyWeights.amplify(37.5, NOW.minusMinutes(2), NOW.minusMinutes(2), NOW, WINDOW), 0.01);
    }

    @Test
    void amplify_更早一次上报的标签_保持长期权重() {
        assertEquals(75d, RecencyWeights.amplify(75, NOW.minusMinutes(5), NOW.minusMinutes(2), NOW, WINDOW), 0.01);
    }

    @Test
    void amplify_会话超过有效期_全部回落长期权重() {
        assertEquals(37.5, RecencyWeights.amplify(37.5, NOW.minusMinutes(40), NOW.minusMinutes(40), NOW, WINDOW), 0.01);
    }

    @Test
    void amplify_长期已经满分_保持不变() {
        assertEquals(100d, RecencyWeights.amplify(100, NOW.minusMinutes(2), NOW.minusMinutes(2), NOW, WINDOW), 0.01);
    }

    @Test
    void amplify_同一秒内的标签_视为同一次上报() {
        assertEquals(100d, RecencyWeights.amplify(37.5, NOW.minusSeconds(1), NOW, NOW, WINDOW), 0.01);
        assertEquals(37.5, RecencyWeights.amplify(37.5, NOW.minusSeconds(3), NOW, NOW, WINDOW), 0.01);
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
}
