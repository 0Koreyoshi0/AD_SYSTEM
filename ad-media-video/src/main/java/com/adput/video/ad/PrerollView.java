package com.adput.video.ad;

import java.util.List;

/**
 * 贴片广告素材。
 *
 * @param adId      广告 ID
 * @param title     标题
 * @param videoUrl  素材地址（图片广告则用封面）
 * @param clickUrl  落地页
 * @param skipAfter 可跳过秒数，固定 5 秒
 */
public record PrerollView(long adId, String title, String videoUrl, String clickUrl, int skipAfter) {
}
