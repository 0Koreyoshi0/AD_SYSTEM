package com.adput.common.dto;

import java.math.BigDecimal;

/**
 * API-05 管理员维护兴趣标签。
 *
 * @param op       UPSERT / DELETE
 * @param tagType  标签类型
 * @param tagValue 标签值
 * @param weight   仅 UPSERT 生效，缺省按 50 计
 */
public record InterestUpsertRequest(String op, String tagType, String tagValue, BigDecimal weight) {
}
