import { request } from './request'

export interface PageView<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface ProductView {
  id: number
  name: string
  categoryId: number
  keywords: string
  price: number
  coverUrl: string
  status: number
}

export interface Category {
  id: number
  parentId: number
  name: string
  sort: number
}

export interface MallAdView {
  id: number
  platformAdId: number
  title: string
  status: string
  syncedAt: string
  stale: boolean
}

export interface AdSubmitPayload {
  title: string
  description?: string
  creativeType: string
  creativeUrl: string
  landingUrl: string
  billingType: string
  bidPrice: number
  budgetTotal: number
  scheduleStart: string
  scheduleEnd: string
  target: {
    categoryIds: number[]
    keywords: string[]
    regions: string[]
    hours: number[]
  }
}

export function categories(): Promise<Category[]> {
  return request.get<Category[]>('/api/public/category')
}

export function publicProducts(page = 1, size = 12): Promise<PageView<ProductView>> {
  return request.get<PageView<ProductView>>('/api/public/product', { page, size })
}

export function publicProduct(id: number): Promise<ProductView> {
  return request.get<ProductView>(`/api/public/product/${id}`)
}

export function myProducts(page = 1, size = 10): Promise<PageView<ProductView>> {
  return request.get<PageView<ProductView>>('/api/mall/product', { page, size })
}

export function createProduct(body: Partial<ProductView>): Promise<ProductView> {
  return request.post<ProductView>('/api/mall/product', body)
}

export function updateProduct(id: number, body: Partial<ProductView>): Promise<ProductView> {
  return request.put<ProductView>(`/api/mall/product/${id}`, body)
}

export function deleteProduct(id: number): Promise<void> {
  return request.del<void>(`/api/mall/product/${id}`)
}

export function createAd(payload: AdSubmitPayload): Promise<MallAdView> {
  return request.post<MallAdView>('/api/mall/ad', payload)
}

export function myAds(): Promise<MallAdView[]> {
  return request.get<MallAdView[]>('/api/mall/ad')
}

export function adStat(id: number, from?: string, to?: string): Promise<unknown> {
  return request.get<unknown>(`/api/mall/ad/${id}/stat`, { from, to })
}

/** 商品详情打开即上报一次浏览行为；失败静默，不能影响用户看商品。 */
export async function reportBrowse(productId: number, staySeconds = 0): Promise<void> {
  try {
    await request.post('/api/mall/browse', { productId, staySeconds })
  } catch {
    /* 埋点失败不影响页面 */
  }
}
