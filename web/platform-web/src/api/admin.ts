import { request } from './request'

/** 与后端 `com.adput.common.dto.PageView` 对齐。 */
export interface PageView<T> {
  records: T[]
  total: number
  page: number
  size: number
}

/** 广告审核列表用的广告视图（只取页面需要的字段）。 */
export interface AdRow {
  id: number
  title: string
  memberId: number
  creativeType: string
  creativeUrl: string
  landingUrl: string
  billingType: string
  bidPrice: number
  budgetTotal: number
  budgetRemaining: number
  status: string
  rejectReason?: string | null
  scheduleStart?: string | null
  scheduleEnd?: string | null
}

export interface MemberRow {
  memberCode: string
  memberName: string
  memberType: string
  siteCode: string
  status: number
}

export interface InterestTag {
  tagType: string
  tagValue: string
  weight: number
}

export interface InterestView {
  uid: string
  tags: InterestTag[]
}

export interface AuditResult {
  adId: number
  status: string
  auditAt: string
}

/** 待审 / 全部广告分页（JWT 管理通道）。 */
export function pageAds(status?: string, page = 1, size = 10): Promise<PageView<AdRow>> {
  return request.get<PageView<AdRow>>('/api/admin/ad/page', { status, page, size })
}

/** 审核：pass=false 时 reason 必填，否则后端返回 40001。 */
export function auditAd(adId: number, pass: boolean, reason = ''): Promise<AuditResult> {
  return request.post<AuditResult>('/api/admin/ad/audit', { adId, pass, reason })
}

export function offlineAd(adId: number): Promise<{ adId: number; status: string }> {
  return request.post('/api/admin/ad/offline', { adId })
}

export function pageMembers(page = 1, size = 10): Promise<PageView<MemberRow>> {
  return request.get<PageView<MemberRow>>('/api/member/page', { page, size })
}

export function fetchInterest(uid: string): Promise<InterestView> {
  return request.get<InterestView>(`/api/admin/interest/${uid}`)
}

export function saveInterestTag(uid: string, tagType: string, tagValue: string, weight: number): Promise<InterestView> {
  return request.put<InterestView>(`/api/admin/interest/${uid}`, { op: 'UPSERT', tagType, tagValue, weight })
}

export function deleteInterestTag(uid: string, tagType: string, tagValue: string): Promise<InterestView> {
  return request.put<InterestView>(`/api/admin/interest/${uid}`, { op: 'DELETE', tagType, tagValue })
}
