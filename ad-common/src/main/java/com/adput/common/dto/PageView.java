package com.adput.common.dto;

import java.util.List;

/** 通用分页响应体，各站点管理端复用。 */
public record PageView<T>(List<T> records, long total, int page, int size) {
}
