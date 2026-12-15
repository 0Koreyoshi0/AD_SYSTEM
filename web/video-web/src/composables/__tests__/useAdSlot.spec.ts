import { describe, expect, it, vi } from 'vitest'
import { nextTick, ref } from 'vue'
import { useAdSlot, type AdSlotDeps, type PrerollAd } from '../useAdSlot'

const AD: PrerollAd = {
  adId: 21,
  title: '旗舰手机前贴片',
  videoUrl: 'https://example.com/ad.mp4',
  clickUrl: '/ad/click?ad=21&target=http://127.0.0.1:8080/product/1',
  skipAfter: 5
}

function fakeDeps(overrides: Partial<AdSlotDeps> = {}): AdSlotDeps & {
  fetchSpy: ReturnType<typeof vi.fn>
  reportSpy: ReturnType<typeof vi.fn>
} {
  const fetchSpy = vi.fn(async () => ({ fallback: false, ads: [AD] }))
  const reportSpy = vi.fn(async () => undefined)
  return {
    uid: () => 'U100003',
    fetchAds: fetchSpy as never,
    reportImpression: reportSpy as never,
    ...overrides,
    fetchSpy,
    reportSpy
  }
}

describe('useAdSlot（短视频站）', () => {
  it('load_没有uid_不发请求且fallback为true', async () => {
    const deps = fakeDeps({ uid: () => '' })
    const slot = useAdSlot('video_preroll', deps)

    await slot.load()

    expect(deps.fetchSpy).not.toHaveBeenCalled()
    expect(slot.fallback.value).toBe(true)
    expect(slot.ads.value).toEqual([])
  })

  it('load_请求超过3秒_降级为fallback且不抛错', async () => {
    vi.useFakeTimers()
    const deps = fakeDeps({
      fetchAds: ((_slot: string, _uid: string, signal: AbortSignal) =>
        new Promise((_resolve, reject) => {
          signal.addEventListener('abort', () => reject(new Error('aborted')))
        })) as never
    })
    const slot = useAdSlot('video_preroll', deps)

    const pending = slot.load()
    await vi.advanceTimersByTimeAsync(3000)
    await pending

    expect(slot.fallback.value).toBe(true)
    expect(slot.loading.value).toBe(false)
    vi.useRealTimers()
  })

  it('load_正常返回_带回贴片素材', async () => {
    const deps = fakeDeps()
    const slot = useAdSlot('video_preroll', deps)

    await slot.load()

    expect(slot.ads.value).toHaveLength(1)
    expect(slot.ads.value[0].skipAfter).toBe(5)
  })

  it('onVisible_同一贴片多次可见_只上报一次曝光', async () => {
    const deps = fakeDeps()
    const slot = useAdSlot('video_preroll', deps)
    await slot.load()

    await slot.onVisible(AD.adId)
    await slot.onVisible(AD.adId)

    expect(deps.reportSpy).toHaveBeenCalledTimes(1)
    expect(deps.reportSpy).toHaveBeenCalledWith(AD.adId, slot.requestId.value)
  })

  it('useAdSlot_登录后uid从空变有_自动重新加载广告', async () => {
    const uid = ref('')
    const deps = fakeDeps({ uid: () => uid.value })
    const slot = useAdSlot('video_preroll', deps)

    await slot.load()
    expect(deps.fetchSpy).not.toHaveBeenCalled()

    uid.value = 'U100001'
    await nextTick()
    await new Promise((resolve) => setTimeout(resolve, 0))

    expect(deps.fetchSpy).toHaveBeenCalledTimes(1)
    expect(slot.ads.value).toEqual([AD])
  })

  it('onVisible_上报失败_静默不抛错', async () => {
    const deps = fakeDeps({
      reportImpression: (async () => {
        throw new Error('平台不可达')
      }) as never
    })
    const slot = useAdSlot('video_preroll', deps)
    await slot.load()

    await expect(slot.onVisible(AD.adId)).resolves.toBeUndefined()
  })
})
