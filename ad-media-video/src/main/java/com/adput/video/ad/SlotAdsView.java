package com.adput.video.ad;

import java.util.List;

/**
 * 广告位结果。
 *
 * @param fallback 是否降级
 * @param ads      素材列表（视频站降级时为空列表，页面不插广告但正常播放）
 */
public record SlotAdsView(boolean fallback, List<PrerollView> ads) {
}
