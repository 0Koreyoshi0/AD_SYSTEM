package com.adput.news.ad;

import java.util.List;

/**
 * 广告位渲染结果。
 *
 * @param fallback 是否降级（平台不可达/平台返回兜底）
 * @param ads      素材列表，可能为空
 */
public record SlotAdsView(boolean fallback, List<AdServeItemView> ads) {
}
