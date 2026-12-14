import { describe, expect, it, vi } from 'vitest'
import { usePlacement, type PlacementDeps, type SlotOption } from '../usePlacement'

const SLOTS: SlotOption[] = [
  { slotCode: 'news_banner', slotName: '新闻首页横幅', siteCode: 'news', capacity: 1, status: 1 },
  { slotCode: 'news_sidebar', slotName: '新闻详情侧边栏', siteCode: 'news', capacity: 1, status: 1 },
  { slotCode: 'video_preroll', slotName: '视频前贴片', siteCode: 'video', capacity: 1, status: 1 }
]

function fakeDeps(): PlacementDeps & {
  saveSpy: ReturnType<typeof vi.fn>
  notifySpy: ReturnType<typeof vi.fn>
} {
  const saveSpy = vi.fn(async () => undefined)
  const notifySpy = vi.fn()
  return { listSlots: async () => SLOTS, savePlacement: saveSpy, notify: notifySpy, saveSpy, notifySpy }
}

describe('usePlacement', () => {
  it('同站选第二个位_前端拦截并提示', async () => {
    const deps = fakeDeps()
    const placement = usePlacement(deps)
    await placement.load()

    placement.toggle('news_banner')
    placement.toggle('news_sidebar')

    expect(deps.notifySpy).toHaveBeenCalledWith('warning', expect.stringContaining('同一站点只能选 1 个广告位'))
    expect(placement.selectedCodes.value).toEqual(['news_sidebar'])
  })

  it('跨站选两个位_都保留', async () => {
    const deps = fakeDeps()
    const placement = usePlacement(deps)
    await placement.load()

    placement.toggle('news_banner')
    placement.toggle('video_preroll')

    expect(placement.selectedCodes.value).toEqual(['news_banner', 'video_preroll'])
  })

  it('保存成功_回显已选位', async () => {
    const deps = fakeDeps()
    const placement = usePlacement(deps)
    await placement.load()
    placement.toggle('news_banner')

    const ok = await placement.save(9)

    expect(ok).toBe(true)
    expect(deps.saveSpy).toHaveBeenCalledWith(9, expect.objectContaining({ slotCodes: ['news_banner'] }))
    expect(placement.selectedCodes.value).toEqual(['news_banner'])
  })

  it('一个位都没选_保存被拦下并提示', async () => {
    const deps = fakeDeps()
    const placement = usePlacement(deps)
    await placement.load()

    const ok = await placement.save(9)

    expect(ok).toBe(false)
    expect(deps.saveSpy).not.toHaveBeenCalled()
    expect(deps.notifySpy).toHaveBeenCalledWith('warning', expect.stringContaining('至少选一个广告位'))
  })

  it('保存失败_展示后端原文', async () => {
    const deps = fakeDeps()
    deps.savePlacement = (async () => {
      throw new Error('同一站点只能选 1 个广告位：news')
    }) as never
    const placement = usePlacement(deps)
    await placement.load()
    placement.toggle('news_banner')

    const ok = await placement.save(9)

    expect(ok).toBe(false)
    expect(deps.notifySpy).toHaveBeenCalledWith('error', '同一站点只能选 1 个广告位：news')
  })
})
