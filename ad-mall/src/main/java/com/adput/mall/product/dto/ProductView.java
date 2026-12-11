package com.adput.mall.product.dto;

import java.math.BigDecimal;

/** 商品视图。 */
public record ProductView(Long id, String name, Long categoryId, String keywords, BigDecimal price,
                          String coverUrl, Integer status) {
}
