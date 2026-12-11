package com.adput.platform.auth;

/**
 * 当前登录用户（来自 JWT 声明）。
 *
 * @param userId   平台账号 ID
 * @param memberId 所属会员 ID
 * @param role     ADMIN / ADVERTISER / PUBLISHER
 * @param username 账号名
 */
public record LoginUser(long userId, long memberId, String role, String username) {
}
