import { request } from './request'

/** 我的广告位（媒体只有启停权）。 */
export interface PublisherSlot {
  slotId: number
  slotCode: string
  slotName: string
  form: string
  capacity: number
  status: number
}

export interface SlotStatRow {
  slotCode: string
  statDate: string
  impressions: number
  clicks: number
  ctr: number
  requests: number
  unfilled: number
  unfilledRate: number
}

export interface PublisherStat {
  impressions: number
  clicks: number
  ctr: number
  requests: number
  unfilled: number
  unfilledRate: number
  rows: SlotStatRow[]
}

export interface SettlementRecord {
  statDate: string
  impressions: number
  clicks: number
  revenue: number
}

export interface SettlementView {
  total: number
  records: SettlementRecord[]
}

/** API-PB1：我的广告位。 */
export function listSlots(): Promise<PublisherSlot[]> {
  return request.get<PublisherSlot[]>('/api/publisher/slots')
}

/** API-PB2：启停。 */
export function setSlotStatus(slotCode: string, status: number): Promise<PublisherSlot> {
  return request.put<PublisherSlot>(`/api/publisher/slots/${slotCode}/status`, { status })
}

/** API-PB3：分位分日数据（含未填充率）。 */
export function fetchPublisherStat(from?: string, to?: string): Promise<PublisherStat> {
  return request.get<PublisherStat>('/api/publisher/stat', { from, to })
}

/** API-PB4：结算单。 */
export function fetchSettlement(from?: string, to?: string): Promise<SettlementView> {
  return request.get<SettlementView>('/api/publisher/settlement', { from, to })
}
