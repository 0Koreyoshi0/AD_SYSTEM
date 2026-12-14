import type { PrerollAd } from './useAdSlot'

/**
 * 贴片素材的来源选择。
 *
 * 视频站首页有两个数据来源：
 * 1. `/api/video/feed` 内嵌的 `preroll`（平台给该 uid 选出的贴片，未登录时为 null）；
 * 2. `/api/slot/video_preroll/ads` 拿到的广告列表（30 秒缓存，用于曝光上报）。
 *
 * 两者都来自平台。以前只认 feed 里的 preroll，一旦 feed 没带（例如 feed 请求与广告位请求
 * 的 uid 参数不一致、或 feed 端降级）就会出现「广告位接口有广告、页面却不插」。
 * 这里统一成：feed 有就用 feed 的，否则回落到广告位接口的第一条。
 */
export function resolvePreroll(feedPreroll: PrerollAd | null | undefined,
                              slotAds: PrerollAd[] | null | undefined): PrerollAd | null {
  if (feedPreroll) {
    return feedPreroll
  }
  if (slotAds && slotAds.length > 0) {
    return slotAds[0]
  }
  return null
}
