package com.adput.platform.member;

/**
 * 会员列表项。刻意不含 {@code appSecret}：密钥只在注册时返回一次。
 */
public record MemberView(String memberCode, String memberName, String memberType, String siteCode, Integer status) {
}
