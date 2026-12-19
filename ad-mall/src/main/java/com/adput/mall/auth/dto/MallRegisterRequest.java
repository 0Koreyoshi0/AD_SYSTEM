package com.adput.mall.auth.dto;

/**
 * 电商站注册请求。
 *
 * @param username 账号（3-32 位字母数字下划线）
 * @param password 口令（至少 8 位）
 * @param userType MERCHANT 商家 / CONSUMER 消费者；省略时按 CONSUMER 处理
 * @param shopName 店铺名（商家注册时用，省略用账号填充）
 * @param nickname 昵称（消费者注册时用，省略用账号填充）
 */
public record MallRegisterRequest(String username, String password, String userType,
                                  String shopName, String nickname) {
}
