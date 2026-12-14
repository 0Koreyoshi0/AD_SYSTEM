import { describe, expect, it } from 'vitest'
import { showPlaceholder } from '../usePlaceholder'
import type { SlotAd } from '../useAdSlot'

const ad: SlotAd = {
  adId: 1,
  title: '旗舰手机限时直降 800',
  imgUrl: 'https://picsum.photos/seed/demo1/728/90',
  clickUrl: 'http://127.0.0.1:5173/product/1'
}

describe('showPlaceholder 占位块', () => {
  it('showPlaceholder_兜底且有广告_不显示占位', () => {
    expect(showPlaceholder(true, [ad])).toBe(false)
  })

  it('showPlaceholder_兜底且无广告_显示占位', () => {
    expect(showPlaceholder(true, [])).toBe(true)
    expect(showPlaceholder(true, null)).toBe(true)
  })

  it('showPlaceholder_未兜底_不显示占位', () => {
    expect(showPlaceholder(false, [])).toBe(false)
  })
})
