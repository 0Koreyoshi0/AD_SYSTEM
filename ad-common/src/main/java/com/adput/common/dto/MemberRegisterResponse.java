package com.adput.common.dto;

/**
 * 会员注册响应。{@code appSecret} 只在注册成功时返回一次，之后无法再取回。
 *
 * @param memberCode 会员编码，如 M_NEWS_001
 * @param appSecret  站点调用签名密钥
 * @param siteCode   站点编码
 */
public record MemberRegisterResponse(String memberCode, String appSecret, String siteCode) {
}
