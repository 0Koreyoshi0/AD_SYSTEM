package com.adput.common.dto;

/**
 * 单条投放结果。媒体站只拿到渲染所需字段，不暴露 score / 出价等竞价内幕。
 */
public record AdServeItem(long adId, String title, String imgUrl, String clickUrl) {
}
