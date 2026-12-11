package com.adput.common.dto;

/**
 * 平台账号登录响应。
 *
 * @param token    JWT（HS256，8 小时有效）
 * @param role     ADMIN / ADVERTISER / PUBLISHER
 * @param memberId 所属会员
 * @param username 账号名
 */
public record LoginResponse(String token, String role, long memberId, String username) {
}
