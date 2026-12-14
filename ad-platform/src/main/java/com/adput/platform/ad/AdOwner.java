package com.adput.platform.ad;

/**
 * 广告归属：由签名站点解析出的「会员 + 广告主账号」。
 *
 * <p>提交时归属一律以这里为准，请求体里的 memberId/advertiserId 不采信（方案 v1.1 §1.5.1 FR-E8）。</p>
 */
public record AdOwner(Long memberId, Long advertiserId) {
}
