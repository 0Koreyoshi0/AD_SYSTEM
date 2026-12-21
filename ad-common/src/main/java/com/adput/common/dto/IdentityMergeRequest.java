package com.adput.common.dto;

/**
 * API-03 跨站账号绑定：把媒体站旧 UID 的画像合并进电商 UID。
 *
 * @param fromUid 媒体站账号自己的 UID（合并后兴趣标签被清空）
 * @param toUid   电商账号的 UID（合并目标）
 */
public record IdentityMergeRequest(String fromUid, String toUid) {
}
