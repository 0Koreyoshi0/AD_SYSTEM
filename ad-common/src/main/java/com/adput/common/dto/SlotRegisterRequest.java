package com.adput.common.dto;

import java.math.BigDecimal;

/** 广告位注册请求（API-08）。 */
public record SlotRegisterRequest(String siteCode, String slotCode, String pageType, String form,
                                  Integer width, Integer height, String billingDefault, BigDecimal floorPrice) {
}
