package com.adput.common.dto;

/**
 * 管理员注册会员请求（电商站或媒体站入驻）。
 *
 * @param memberName 会员名称
 * @param memberType MERCHANT 电商会员 / MEDIA 媒体会员
 * @param siteCode   站点编码，注册后不可更改
 */
public record MemberRegisterRequest(String memberName, String memberType, String siteCode) {
}
