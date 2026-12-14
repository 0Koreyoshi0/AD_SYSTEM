import { ref } from 'vue'
import type { AdTarget, SlotOption } from '../api/advertiser'

export type { SlotOption }

/**
 * 投放应答规则的选择逻辑（v1.1 §七）：
 * 每条广告**每个站点至多 1 个广告位**，跨站可多选。前端先拦，后端再校验一次。
 */
export interface PlacementDeps {
  listSlots: () => Promise<SlotOption[]>
  savePlacement: (adId: number, body: { slotCodes: string[]; target?: AdTarget }) => Promise<void>
  notify: (type: 'success' | 'warning' | 'error', message: string) => void
}

export function usePlacement(deps: PlacementDeps) {
  const slots = ref<SlotOption[]>([])
  const selectedCodes = ref<string[]>([])
  const error = ref('')
  const saving = ref(false)

  async function load(current: string[] = []): Promise<void> {
    error.value = ''
    try {
      const all = await deps.listSlots()
      slots.value = all.filter((slot) => slot.status === 1)
      selectedCodes.value = current.filter((code) => slots.value.some((slot) => slot.slotCode === code))
    } catch (e) {
      error.value = messageOf(e)
    }
  }

  function siteOf(slotCode: string): string {
    return slots.value.find((slot) => slot.slotCode === slotCode)?.siteCode ?? ''
  }

  /** 同站点冲突时报一条提示并让新选择替换旧选择（永远保持「每站 1 位」）。 */
  function toggle(slotCode: string): void {
    if (selectedCodes.value.includes(slotCode)) {
      selectedCodes.value = selectedCodes.value.filter((code) => code !== slotCode)
      return
    }
    const site = siteOf(slotCode)
    const conflict = selectedCodes.value.find((code) => siteOf(code) === site)
    if (conflict) {
      deps.notify('warning', `同一站点只能选 1 个广告位：${site || slotCode}，已用新选择替换`)
      selectedCodes.value = selectedCodes.value.filter((code) => code !== conflict)
    }
    selectedCodes.value = [...selectedCodes.value, slotCode]
  }

  async function save(adId: number, target?: AdTarget): Promise<boolean> {
    if (selectedCodes.value.length === 0) {
      deps.notify('warning', '至少选一个广告位，否则这条广告永远不会投放')
      return false
    }
    saving.value = true
    try {
      await deps.savePlacement(adId, { slotCodes: [...selectedCodes.value], target })
      deps.notify('success', '投放应答规则已保存')
      return true
    } catch (e) {
      deps.notify('error', messageOf(e))
      return false
    } finally {
      saving.value = false
    }
  }

  return { slots, selectedCodes, error, saving, load, toggle, save, siteOf }
}

function messageOf(e: unknown): string {
  return e instanceof Error ? e.message : String(e)
}
