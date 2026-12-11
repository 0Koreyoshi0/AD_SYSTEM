package com.adput.common.dto;

/**
 * API-02 身份校验请求：站点拿到 URL 上的 uid 后向平台确认其有效性。
 *
 * @param siteCode 调用方站点编码
 * @param uid      待校验的全局 UID
 */
public record IdentityVerifyRequest(String siteCode, String uid) {
}
