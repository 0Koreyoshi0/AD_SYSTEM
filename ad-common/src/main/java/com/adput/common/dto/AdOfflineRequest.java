package com.adput.common.dto;

/** 广告下线请求（API-??：运营/广告主手动下线）。 */
public record AdOfflineRequest(long adId, Long operatorId) {
}
