package com.adput.mall.auth.dto;

/** 电商站登录请求。userType 取 MERCHANT 或 CONSUMER。 */
public record MallLoginRequest(String username, String password, String userType) {
}
