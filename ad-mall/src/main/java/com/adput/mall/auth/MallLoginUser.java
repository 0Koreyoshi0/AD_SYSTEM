package com.adput.mall.auth;

import com.adput.common.constant.UserType;

/**
 * 电商站登录态。
 *
 * @param userId   本地账号 ID（商家或消费者）
 * @param userType MERCHANT / CONSUMER
 * @param uid      平台全局 UID，降级时为 null
 * @param username 账号名
 */
public record MallLoginUser(long userId, UserType userType, String uid, String username) {
}
