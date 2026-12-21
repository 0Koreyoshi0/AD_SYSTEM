package com.adput.platform.identity;

/**
 * 跨站账号绑定结果。
 *
 * @param merged 是否发生了合并（旧 UID 有新兴趣可并）
 * @param fromUid 旧 UID
 * @param toUid   新 UID
 */
public record IdentityMergeResponse(boolean merged, String fromUid, String toUid) {
}
