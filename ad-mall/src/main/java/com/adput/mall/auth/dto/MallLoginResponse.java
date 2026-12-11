package com.adput.mall.auth.dto;

/**
 * 电商站登录响应。
 *
 * @param token    电商站自己的 JWT
 * @param userType MERCHANT / CONSUMER
 * @param uid      平台全局 UID；平台不可达时为 null
 * @param degraded 是否发生降级（平台不可达但仍允许登录）
 */
public record MallLoginResponse(String token, String userType, String uid, boolean degraded) {
}
