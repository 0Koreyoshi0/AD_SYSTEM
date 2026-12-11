package com.adput.news.ad;

/** 媒体站返回给前端的广告位素材（不透出 score/出价）。 */
public record AdServeItemView(long adId, String title, String imgUrl, String clickUrl) {
}
