package com.adput.common.constant;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdStatusTest {

    @Test
    void canTransitionTo_待审到上线_允许() {
        assertTrue(AdStatus.AUDITING.canTransitionTo(AdStatus.ONLINE));
    }

    @Test
    void canTransitionTo_待审到耗尽_拒绝() {
        assertFalse(AdStatus.AUDITING.canTransitionTo(AdStatus.EXHAUSTED));
    }

    @Test
    void canTransitionTo_耗尽到上线_拒绝() {
        assertFalse(AdStatus.EXHAUSTED.canTransitionTo(AdStatus.ONLINE));
    }

    @Test
    void canTransitionTo_上线到耗尽_允许() {
        assertTrue(AdStatus.ONLINE.canTransitionTo(AdStatus.EXHAUSTED));
    }

    @Test
    void canTransitionTo_驳回后重投_允许() {
        assertTrue(AdStatus.REJECTED.canTransitionTo(AdStatus.AUDITING));
    }

    @Test
    void canTransitionTo_上线到驳回_拒绝() {
        assertFalse(AdStatus.ONLINE.canTransitionTo(AdStatus.REJECTED));
    }
}
