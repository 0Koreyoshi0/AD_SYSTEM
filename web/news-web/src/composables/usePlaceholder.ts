import type { SlotAd } from './useAdSlot'

/**
 * 是否渲染「广告位占位」块。
 *
 * 平台的 fallback 语义是「没有命中定向、用兜底填充」，此时 ads 里**仍然有广告**，
 * 所以判断占位必须同时满足「标记为兜底」且「一条广告都没有」，
 * 否则同一位置会出现「广告条 + 占位块」两个东西。
 */
export function showPlaceholder(fallback: boolean, ads: SlotAd[] | null | undefined): boolean {
  return fallback && (!ads || ads.length === 0)
}
