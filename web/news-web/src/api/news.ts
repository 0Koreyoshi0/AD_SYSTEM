import { request } from './request'

export interface SlotAd {
  adId: number
  title: string
  imgUrl: string
  clickUrl: string
}

export interface SlotAdsView {
  fallback: boolean
  ads: SlotAd[]
}

export interface Article {
  id: number
  category: string
  title: string
  summary: string
  coverUrl: string
  content?: string
  publishedAt: string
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

/** 广告位（`AbortSignal` 由 useAdSlot 传入，3 秒超时就靠它中断）。 */
export function slotAds(slotCode: string, uid: string, signal?: AbortSignal): Promise<SlotAdsView> {
  return request.get<SlotAdsView>(`/api/slot/${slotCode}/ads`, { uid }, { signal })
}

export function reportImpression(adId: number, requestId: string): Promise<unknown> {
  return request.post('/api/event/impression', { adId, requestId })
}

export function newsList(page = 1, size = 10): Promise<PageView<Article>> {
  return request.get<PageView<Article>>('/api/news/list', { page, size })
}

export function newsDetail(id: number): Promise<Article> {
  return request.get<Article>(`/api/news/${id}`)
}

export function publisherRevenue(from?: string, to?: string): Promise<RevenueView> {
  return request.get<RevenueView>('/api/publisher/revenue', { from, to })
}
