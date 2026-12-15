import { describe, expect, it, vi } from 'vitest'
import { nextTick, ref } from 'vue'
import { useAdSlot, type AdSlotDeps, type SlotAd } from '../useAdSlot'

const AD: SlotAd = {
  adId: 11,
  title: '旗舰手机限时特惠',
  imgUrl: 'https://picsum.photos/seed/ad/640/120',
  clickUrl: '/ad/click?ad=11&target=http://127.0.0.1:8080/product/1'
}

function fakeDeps(overrides: Partial<AdSlotDeps> = {}): AdSlotDeps & {
  fetchSpy: ReturnType<typeof vi.fn>
  reportSpy: ReturnType<typeof vi.fn>
} {
  const fetchSpy = vi.fn(async () => ({ fallback: false, ads: [AD] }))
  const reportSpy = vi.fn(async () => undefined)
  return {
    uid: () => 'U100001',
    fetchAds: fetchSpy as never,
    reportImpression: reportSpy as never,
    ...overrides,
    fetchSpy,
    reportSpy
  }
}

describe('useAdSlot', () => {
  it('load_没有uid_不发请求且fallback为true', async () => {
    const deps = fakeDeps({ uid: () => '' })
    const slot = useAdSlot('news_banner', deps)

    await slot.load()

    expect(deps.fetchSpy).not.toHaveBeenCalled()
    expect(slot.fallback.value).toBe(true)
    expect(slot.ads.value).toEqual([])
  })

  it('load_请求超过3秒_降级为fallback且不抛错', async () => {
    vi.useFakeTimers()
    const deps = fakeDeps({
      uid: () => 'U100001',
      fetchAds: ((_slot: string, _uid: string, signal: AbortSignal) =>
        new Promise((_resolve, reject) => {
          signal.addEventListener('abort', () => reject(new Error('aborted')))
        })) as never
    })
    const slot = useAdSlot('news_banner', deps)

    const pending = slot.load()
    await vi.advanceTimersByTimeAsync(3000)
    await pending

    expect(slot.fallback.value).toBe(true)
    expect(slot.ads.value).toEqual([])
    expect(slot.loading.value).toBe(false)
    vi.useRealTimers()
  })

  it('load_正常返回_带回素材与requestId', async () => {
    const deps = fakeDeps()
    const slot = useAdSlot('news_banner', deps)

    await slot.load()

    expect(deps.fetchSpy).toHaveBeenCalledTimes(1)
    expect(slot.ads.value).toHaveLength(1)
    expect(slot.fallback.value).toBe(false)
    expect(slot.requestId.value).not.toBe('')
  })

  it('onVisible_同一广告可见多次_只上报一次曝光', async () => {
    const deps = fakeDeps()
    const slot = useAdSlot('news_banner', deps)
    await slot.load()

    await slot.onVisible(AD.adId)
    await slot.onVisible(AD.adId)
    await slot.onVisible(99)

    expect(deps.reportSpy).toHaveBeenCalledTimes(2)
    expect(deps.reportSpy).toHaveBeenCalledWith(AD.adId, slot.requestId.value)
  })

  it('onVisible_上报失败_静默不抛错', async () => {
    const deps = fakeDeps({
      reportImpression: (async () => {
        throw new Error('平台不可达')
      }) as never
    })
    const slot = useAdSlot('news_banner', deps)
    await slot.load()

    await expect(slot.onVisible(AD.adId)).resolves.toBeUndefined()
  })

  it('useAdSlot_登录后uid从空变有_自动重新加载广告', async () => {
    const uid = ref('')
    const deps = fakeDeps({ uid: () => uid.value })
    const slot = useAdSlot('news_banner', deps)

    await slot.load()
    expect(deps.fetchSpy).not.toHaveBeenCalled()

    uid.value = 'U100001'
    await nextTick()
    await new Promise((resolve) => setTimeout(resolve, 0))

    expect(deps.fetchSpy).toHaveBeenCalledTimes(1)
    expect(slot.ads.value).toEqual([AD])
  })
})
