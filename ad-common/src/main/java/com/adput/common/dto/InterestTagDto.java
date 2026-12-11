package com.adput.common.dto;

import java.math.BigDecimal;

/**
 * 兴趣标签。
 *
 * @param tagType  CATEGORY / KEYWORD / BRAND
 * @param tagValue 标签值
 * @param weight   0~100 的权重
 */
public record InterestTagDto(String tagType, String tagValue, BigDecimal weight) {
}
