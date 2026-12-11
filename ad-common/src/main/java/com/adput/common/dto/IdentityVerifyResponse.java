package com.adput.common.dto;

/**
 * API-02 身份校验响应。
 *
 * @param valid    该 UID 是否是平台已登记的全局用户
 * @param uid      被校验的 UID（回显，便于日志对齐）
 * @param nickname 平台侧昵称，站点可用于展示
 */
public record IdentityVerifyResponse(boolean valid, String uid, String nickname) {
}
