package com.adput.common.dto;

import java.util.List;

/**
 * API-04 响应：某 UID 的兴趣档案。
 */
public record InterestView(String uid, List<InterestTagDto> tags) {
}
