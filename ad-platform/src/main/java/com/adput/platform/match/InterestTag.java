package com.adput.platform.match;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 兴趣标签（打分输入）。
 *
 * @param tagType      CATEGORY / KEYWORD / BRAND
 * @param tagValue     标签值
 * @param weight       0~100
 * @param lastActiveAt 该标签最近一次活跃时间；用于「最近看过的商品优先」排序，未知为 null
 */
public record InterestTag(String tagType, String tagValue, BigDecimal weight, LocalDateTime lastActiveAt) {

    /** 无活跃时间（老调用方/用例）→ 排序时视为最旧。 */
    public InterestTag(String tagType, String tagValue, BigDecimal weight) {
        this(tagType, tagValue, weight, null);
    }
}
