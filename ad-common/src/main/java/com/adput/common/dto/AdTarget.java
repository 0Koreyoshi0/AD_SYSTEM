package com.adput.common.dto;

import java.util.List;

/**
 * 四维定向条件（对应 advertiser_ad.target_json）。
 *
 * @param categoryIds 类目定向
 * @param keywords    关键词定向
 * @param regions     地域定向
 * @param hours       时段定向（0~23）
 */
public record AdTarget(List<Long> categoryIds, List<String> keywords, List<String> regions, List<Integer> hours) {

    /** 四维全空视为「无定向」，方案要求拒绝。 */
    public boolean isEmpty() {
        return isEmptyList(categoryIds) && isEmptyList(keywords) && isEmptyList(regions) && isEmptyList(hours);
    }

    private static boolean isEmptyList(List<?> list) {
        return list == null || list.isEmpty();
    }
}
