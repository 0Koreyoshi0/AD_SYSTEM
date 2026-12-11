package com.adput.common.constant;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 广告状态机（见方案 §4.4.3）。
 *
 * <pre>
 * DRAFT -> AUDITING
 * AUDITING -> ONLINE | REJECTED
 * ONLINE -> OFFLINE | EXHAUSTED | EXPIRED
 * REJECTED -> AUDITING
 * OFFLINE -> AUDITING
 * </pre>
 */
public enum AdStatus {

    DRAFT,
    AUDITING,
    ONLINE,
    REJECTED,
    OFFLINE,
    EXHAUSTED,
    EXPIRED;

    private static final Map<AdStatus, Set<AdStatus>> TRANSITIONS = Map.of(
            DRAFT, EnumSet.of(AUDITING),
            AUDITING, EnumSet.of(ONLINE, REJECTED),
            ONLINE, EnumSet.of(OFFLINE, EXHAUSTED, EXPIRED),
            REJECTED, EnumSet.of(AUDITING),
            OFFLINE, EnumSet.of(AUDITING),
            EXHAUSTED, Collections.emptySet(),
            EXPIRED, Collections.emptySet());

    public boolean canTransitionTo(AdStatus target) {
        if (target == null) {
            return false;
        }
        return TRANSITIONS.getOrDefault(this, Collections.emptySet()).contains(target);
    }
}
