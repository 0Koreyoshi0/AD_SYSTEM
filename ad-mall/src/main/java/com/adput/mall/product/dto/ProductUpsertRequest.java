package com.adput.mall.product.dto;

import java.math.BigDecimal;

/** 商品新增/修改请求（商家）。 */
public record ProductUpsertRequest(String name, Long categoryId, String keywords, BigDecimal price,
                                   String coverUrl, Integer status) {
}
