import { describe, expect, it, vi } from 'vitest'
import { useSlots, type PublisherSlot, type SlotsDeps } from '../useSlots'

const ROWS: PublisherSlot[] = [
  { slotId: 1, slotCode: 'news_banner', slotName: '新闻首页横幅', form: 'BANNER', capacity: 1, status: 1 },
  { slotId: 2, slotCode: 'news_sidebar', slotName: '新闻详情侧边栏', form: 'SIDEBAR', capacity: 1, status: 1 }
]

function fakeDeps(): SlotsDeps & { statusSpy: ReturnType<typeof vi.fn> } {
  const statusSpy = vi.fn(async (slotCode: string, status: number) => ({ ...ROWS[0], slotCode, status }))
  return { listSlots: async () => ROWS, setSlotStatus: statusSpy as never, notify: vi.fn(), statusSpy }
}

describe('useSlots', () => {
  it('关闭开关_调用接口并更新状态', async () => {
    const deps = fakeDeps()
    const slots = useSlots(deps)
    await slots.load()

    await slots.toggle(ROWS[0])

    expect(deps.statusSpy).toHaveBeenCalledWith('news_banner', 0)
    expect(slots.rows.value[0].status).toBe(0)
  })

  it('再次打开_状态回到1', async () => {
    const deps = fakeDeps()
    const slots = useSlots(deps)
    await slots.load()
    await slots.toggle(ROWS[0])

    await slots.toggle({ ...ROWS[0], status: 0 })

    expect(deps.statusSpy).toHaveBeenLastCalledWith('news_banner', 1)
    expect(slots.rows.value[0].status).toBe(1)
  })

  it('接口失败_保留原状态并提示', async () => {
    const deps = fakeDeps()
    deps.setSlotStatus = (async () => {
      throw new Error('广告位不属于当前媒体会员')
    }) as never
    const slots = useSlots(deps)
    await slots.load()

    await slots.toggle(ROWS[0])

    expect(slots.rows.value[0].status).toBe(1)
    expect(deps.notify).toHaveBeenCalledWith('error', '广告位不属于当前媒体会员')
  })
})
