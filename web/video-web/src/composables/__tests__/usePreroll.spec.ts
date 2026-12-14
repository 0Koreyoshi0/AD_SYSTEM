import { describe, expect, it } from 'vitest'
import { resolvePreroll } from '../usePreroll'
import type { PrerollAd } from '../useAdSlot'

const ad: PrerollAd = {
  adId: 1,
  title: '旗舰手机限时直降 800',
  videoUrl: 'https://picsum.photos/seed/demo1/728/90',
  clickUrl: 'http://127.0.0.1:8080/product/1',
  skipAfter: 5
}

describe('resolvePreroll 贴片来源', () => {
  it('resolvePreroll_feed内嵌贴片_优先使用feed', () => {
    const feedAd = { ...ad, adId: 99 }
    expect(resolvePreroll(feedAd, [ad])?.adId).toBe(99)
  })

  it('resolvePreroll_feed没有贴片_回落到广告位接口', () => {
    expect(resolvePreroll(null, [ad])?.adId).toBe(1)
  })

  it('resolvePreroll_两个来源都空_不插广告', () => {
    expect(resolvePreroll(null, [])).toBeNull()
    expect(resolvePreroll(undefined, null)).toBeNull()
  })
})
