import { describe, expect, it, vi } from 'vitest'
import { canResubmit, useMyAds } from '../useMyAds'
import type { MallAdView } from '../../api/mall'

function row(overrides: Partial<MallAdView> = {}): MallAdView {
  return {
    id: 1,
    platformAdId: 1001,
    title: '测试广告',
    status: 'AUDITING',
    syncedAt: '2026-12-14T10:00:00',
    stale: false,
    detailAvailable: true,
    ...overrides
  }
}

describe('canResubmit 重投资格', () => {
  it('canResubmit_已驳回或已下线_允许重投', () => {
    expect(canResubmit('REJECTED')).toBe(true)
    expect(canResubmit('OFFLINE')).toBe(true)
    expect(canResubmit(' offline ')).toBe(true)
  })

  it('canResubmit_其他状态或空值_不允许重投', () => {
    expect(canResubmit('ONLINE')).toBe(false)
    expect(canResubmit('AUDITING')).toBe(false)
    expect(canResubmit(null)).toBe(false)
    expect(canResubmit('')).toBe(false)
  })
})

describe('useMyAds 我的广告', () => {
  it('load_成功_填充行并清除错误', async () => {
    const deps = { myAds: vi.fn().mockResolvedValue([row()]), resubmitAd: vi.fn() }
    const vm = useMyAds(deps)
    await vm.load()
    expect(vm.rows.value).toHaveLength(1)
    expect(vm.error.value).toBe('')
    expect(vm.loading.value).toBe(false)
  })

  it('load_平台不可达_记录错误并清空行', async () => {
    const deps = { myAds: vi.fn().mockRejectedValue(new Error('平台不可达')), resubmitAd: vi.fn() }
    const vm = useMyAds(deps)
    await vm.load()
    expect(vm.rows.value).toHaveLength(0)
    expect(vm.error.value).toBe('平台不可达')
  })

  it('resubmit_成功后_重新拉取列表', async () => {
    const myAdsMock = vi.fn().mockResolvedValue([row({ status: 'AUDITING' })])
    const resubmitMock = vi.fn().mockResolvedValue(row())
    const vm = useMyAds({ myAds: myAdsMock, resubmitAd: resubmitMock })
    await vm.resubmit({
      adId: 1001,
      title: '改过的标题',
      creativeType: 'IMAGE',
      creativeUrl: 'https://example.com/a.png',
      landingUrl: 'http://127.0.0.1:8080/product/1',
      billingType: 'CPM',
      bidPrice: 8,
      budgetTotal: 300,
      scheduleStart: '2026-12-01T00:00:00',
      scheduleEnd: '2026-12-31T23:59:59',
      target: { categoryIds: [1], keywords: [], regions: [], hours: [] }
    })
    expect(resubmitMock).toHaveBeenCalledTimes(1)
    expect(myAdsMock).toHaveBeenCalledTimes(1)
  })

  it('stale_任一行标记过期_整体提示数据可能过期', async () => {
    const deps = { myAds: vi.fn().mockResolvedValue([row({ stale: true })]), resubmitAd: vi.fn() }
    const vm = useMyAds(deps)
    await vm.load()
    expect(vm.stale.value).toBe(true)
  })
})
describe('useMyAds 轮询', () => {
  it('startPolling_到点_自动刷新且可停止', async () => {
    vi.useFakeTimers()
    const myAdsMock = vi.fn().mockResolvedValue([row()])
    const vm = useMyAds({ myAds: myAdsMock, resubmitAd: vi.fn() }, 1000)
    vm.startPolling()
    await vi.advanceTimersByTimeAsync(1000)
    expect(myAdsMock).toHaveBeenCalledTimes(1)
    vm.stopPolling()
    await vi.advanceTimersByTimeAsync(3000)
    expect(myAdsMock).toHaveBeenCalledTimes(1)
    vi.useRealTimers()
  })
})