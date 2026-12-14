import { ref } from 'vue'
import type { PublisherSlot } from '../api/publisher'

export type { PublisherSlot }

/** 媒体库存开关：媒体只有启停权（不参与定价与排序）。 */
export interface SlotsDeps {
  listSlots: () => Promise<PublisherSlot[]>
  setSlotStatus: (slotCode: string, status: number) => Promise<PublisherSlot>
  notify: (type: 'success' | 'warning' | 'error', message: string) => void
}

export function useSlots(deps: SlotsDeps) {
  const rows = ref<PublisherSlot[]>([])
  const error = ref('')

  async function load(): Promise<void> {
    error.value = ''
    try {
      rows.value = await deps.listSlots()
    } catch (e) {
      error.value = e instanceof Error ? e.message : String(e)
    }
  }

  /** 切换开关键：status 1=开放 0=关闭；失败时保留原状态并提示。 */
  async function toggle(slot: PublisherSlot): Promise<void> {
    const target = slot.status === 1 ? 0 : 1
    try {
      const updated = await deps.setSlotStatus(slot.slotCode, target)
      rows.value = rows.value.map((row) =>
        row.slotCode === slot.slotCode ? { ...row, status: updated.status } : row
      )
      deps.notify('success', `${slot.slotCode} 已${target === 1 ? '开放' : '关闭'}`)
    } catch (e) {
      deps.notify('error', e instanceof Error ? e.message : String(e))
    }
  }

  return { rows, error, load, toggle }
}
