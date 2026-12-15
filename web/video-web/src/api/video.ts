import { request } from './request'

export interface PrerollAd {
  adId: number
  title: string
  videoUrl: string
  clickUrl: string
  /** 可跳过秒数（后端固定 5 秒）。 */
  skipAfter: number
}

export interface SlotAdsView {
  fallback: boolean
  ads: PrerollAd[]
}

export interface FeedItem {
  id: number
  author: string
  caption: string
  coverUrl: string
  videoUrl: string
  duration: number
  likeCnt: number
  preroll?: PrerollAd | null
}

export interface PageView<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface RevenueRecord {
  statDate: string
  impressions: number
  clicks: number
  revenue: number
}

export interface RevenueView {
  total: number
  records: RevenueRecord[]
  stale: boolean
}

export function slotAds(slotCode: string, uid: string, signal?: AbortSignal): Promise<SlotAdsView> {
  return request.get<SlotAdsView>(`/api/slot/${slotCode}/ads`, { uid }, { signal })
}

export function reportImpression(adId: number, requestId: string): Promise<unknown> {
  return request.post('/api/event/impression', { adId, requestId })
}

/** 视频流：带上 uid 后后端会在每条视频里内嵌该用户的贴片（未登录不带）。 */
export function videoFeed(page = 1, size = 6, uid?: string | null): Promise<PageView<FeedItem>> {
  const params: Record<string, unknown> = { page, size }
  if (uid) {
    params.uid = uid
  }
  return request.get<PageView<FeedItem>>('/api/video/feed', params)
}

export function publisherRevenue(from?: string, to?: string): Promise<RevenueView> {
  return request.get<RevenueView>('/api/publisher/revenue', { from, to })
}
