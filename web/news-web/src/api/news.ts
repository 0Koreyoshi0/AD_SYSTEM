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

/** 广告位（`AbortSignal` 由 useAdSlot 传入，3 秒超时就靠它中断）。 */
export function slotAds(slotCode: string, uid: string, signal?: AbortSignal): Promise<SlotAdsView> {
  return request.get<SlotAdsView>(`/api/slot/${slotCode}/ads`, { uid }, { signal })
}

export function reportImpression(adId: number, requestId: string): Promise<unknown> {
  return request.post('/api/event/impression', { adId, requestId })
}

export function newsList(page = 1, size = 10, q?: string): Promise<PageView<Article>> {
  return request.get<PageView<Article>>('/api/news/list', { page, size, q })
}

export function newsDetail(id: number): Promise<Article> {
  return request.get<Article>(`/api/news/${id}`)
}

/** 绑定电商账号：把当前读者账号的推荐 UID 换成电商 UID（同时合并旧 UID 的兴趣）。 */
export function bindReader(uid: string): Promise<void> {
  return request.post<void>('/api/reader/bind', { uid })
}
