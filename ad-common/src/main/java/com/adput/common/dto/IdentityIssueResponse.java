package com.adput.common.dto;

/**
 * API-01 身份签发响应。
 *
 * @param uid      全局 UID，如 U100001
 * @param ticket   平台签发的跨站票据（平台密钥 HMAC，站点可本地校验，无需回调平台）
 * @param expireAt 票据过期时间（毫秒时间戳）
 */
public record IdentityIssueResponse(String uid, String ticket, long expireAt) {
}
