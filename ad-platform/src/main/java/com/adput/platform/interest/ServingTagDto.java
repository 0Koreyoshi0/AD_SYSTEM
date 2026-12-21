package com.adput.platform.interest;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 投放打分的兴趣标签：有效权重 + 最近活跃时间。
 *
 * <p>{@code lastActiveAt} 供「最近看过的商品优先」排序用；
 * 对外接口仍返回 {@link com.adput.common.dto.InterestTagDto}（不含时间）。</p>
 */
public record ServingTagDto(String tagType, String tagValue, BigDecimal weight, LocalDateTime lastActiveAt) {
}
