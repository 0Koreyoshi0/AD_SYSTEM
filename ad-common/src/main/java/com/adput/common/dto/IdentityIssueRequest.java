package com.adput.common.dto;

/**
 * API-01 身份签发请求：站点把本地账号换成全局 UID。
 *
 * @param siteCode      调用方站点编码 mall / news / video / platform
 * @param localUserId   站点本地账号标识（如 ad_mall.consumer.id）
 * @param localUserName 站点本地昵称，仅首次建档时使用
 */
public record IdentityIssueRequest(String siteCode, String localUserId, String localUserName) {
}
