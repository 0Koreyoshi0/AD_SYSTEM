import { getToken, request } from './request'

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
  /** 审核驳回理由（平台镜像，平台不可达时可能是上次同步值） */
  rejectReason?: string | null
  /** 最近审核时间 */
  auditAt?: string | null
  syncedAt: string
  /** 平台不可达时为 true，页面需要提示数据可能过期 */
  stale: boolean
  /** false 表示平台已查不到这条广告（历史引用），投放参数为空、不能重投 */
  detailAvailable: boolean
  // 以下为投放参数，仅供重投表单回填（平台返回透传，本站不落库）
  creativeType?: string
  creativeUrl?: string
  landingUrl?: string
  billingType?: string
  bidPrice?: number
  budgetTotal?: number
  budgetRemaining?: number
  scheduleStart?: string
  scheduleEnd?: string
  targetJson?: string
}

/** 重投载荷：在提交载荷基础上带 adId（平台广告 ID）。 */
export interface AdResubmitPayload extends AdSubmitPayload {
  adId: number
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

export function publicProducts(page = 1, size = 12, q?: string): Promise<PageView<ProductView>> {
  return request.get<PageView<ProductView>>('/api/public/product', { page, size, q })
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

/** 已驳回/已下线的广告改完重新送审（必须先改动实质内容，最终仍要平台审核）。 */
export function resubmitAd(payload: AdResubmitPayload): Promise<MallAdView> {
  return request.post<MallAdView>('/api/mall/ad', payload)
}

export function myAds(): Promise<MallAdView[]> {
  return request.get<MallAdView[]>('/api/mall/ad')
}

export function adStat(id: number, from?: string, to?: string): Promise<unknown> {
  return request.get<unknown>(`/api/mall/ad/${id}/stat`, { from, to })
}

/**
 * 商品详情打开即上报一次浏览行为；失败静默，不能影响用户看商品。
 *
 * <p>未登录直接跳过：没有全局 UID 就没有画像可算，而且这个接口要求登录态，
 * 硬发会拿到 401、被全局处理器踢到登录页——那样「未登录也能看商品详情」就废了。</p>
 */
export async function reportBrowse(productId: number, staySeconds = 0): Promise<void> {
  if (!getToken()) {
    return
  }
  try {
    await request.post('/api/mall/browse', { productId, staySeconds })
  } catch {
    /* 埋点失败不影响页面 */
  }
}
