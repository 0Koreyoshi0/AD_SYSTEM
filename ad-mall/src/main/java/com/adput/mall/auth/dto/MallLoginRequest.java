package com.adput.mall.auth.dto;

/** 电商站登录请求。userType 可取 MERCHANT 或 CONSUMER，省略时按账号自动识别。 */
public record MallLoginRequest(String username, String password, String userType) {
}
