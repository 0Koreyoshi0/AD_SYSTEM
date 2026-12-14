import { request } from './request'
import type { PageView } from './admin'

/** 人群定向（与后端 `com.adput.common.dto.AdTarget` 对齐）。 */
export interface AdTarget {
  categoryIds: number[]
  keywords: string[]
  regions: string[]
  hours: number[]
}

/** 广告位选项：广告主选位用，按站点分组、每站单选。 */
export interface SlotOption {
  slotCode: string
  slotName: string
  siteCode: string
  capacity: number
  status: number
}

export interface MyAdRow {
  adId: number
  title: string
  status: string
  bidPrice: number
  budgetRemaining: number
  slotCodes: string[]
  rejectReason?: string | null
}

export interface SiteStat {
  siteCode: string
  impressions: number
  clicks: number
  cost: number
  ctr: number
  invited: number
  decided: number
  unfilled: number
}

export interface AdvertiserStat {
  impressions: number
  clicks: number
  cost: number
  ctr: number
  sites: SiteStat[]
}

/** API-PA1：我的广告。 */
export function pageMyAds(status?: string, page = 1, size = 10): Promise<PageView<MyAdRow>> {
  return request.get<PageView<MyAdRow>>('/api/advertiser/ad/page', { status, page, size })
}

/** 可选广告位目录（按站点分组展示）。 */
export function listSlotCatalog(): Promise<SlotOption[]> {
  return request.get<SlotOption[]>('/api/advertiser/slots')
}

/** API-PA2：投放应答规则（位置 + 人群），不触发重审。 */
export function savePlacement(adId: number, body: { slotCodes: string[]; target?: AdTarget }): Promise<void> {
  return request.put<void>(`/api/advertiser/ad/${adId}/placement`, body)
}

/** API-PA3：下线。 */
export function offlineMyAd(adId: number): Promise<{ adId: number; status: string }> {
  return request.post('/api/advertiser/ad/offline', { adId })
}

/** API-PA4：分站点效果。 */
export function fetchAdvertiserStat(from?: string, to?: string): Promise<AdvertiserStat> {
  return request.get<AdvertiserStat>('/api/advertiser/stat', { from, to })
}

/** API-PA5：改被驳回广告的内容并重投。 */
export function resubmitAd(adId: number, body: Record<string, unknown>): Promise<{ adId: number; status: string }> {
  return request.put(`/api/advertiser/ad/${adId}`, body)
}
