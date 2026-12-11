package com.adput.platform.match;

import java.math.BigDecimal;

/**
 * 兴趣标签（打分输入）。
 *
 * @param tagType  CATEGORY / KEYWORD / BRAND
 * @param tagValue 标签值
 * @param weight   0~100
 */
public record InterestTag(String tagType, String tagValue, BigDecimal weight) {
}
