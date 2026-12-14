import { ref } from 'vue'
import type { AdTarget, SlotOption } from '../api/advertiser'

export type { SlotOption }

/**
 * 投放应答规则的选择逻辑（需求终稿 §1）：
 *
 * - **不选投放位 = 任意站点任意广告位**，由平台在媒体站请求时现场分配（默认就是自动分配）；
 * - 高级用户仍可手工指定，手工配置时每条广告**每个站点至多 1 个广告位**，跨站可多选；
 *   手工配置的广告按人工配置投，不参与自动分配。前端先拦，后端再校验一次。
 */
export interface PlacementDeps {
  listSlots: () => Promise<SlotOption[]>
  savePlacement: (adId: number, body: { slotCodes: string[]; target?: AdTarget }) => Promise<void>
  notify: (type: 'success' | 'warning' | 'error', message: string) => void
}

export function usePlacement(deps: PlacementDeps) {
  const slots = ref<SlotOption[]>([])
  const selectedCodes = ref<string[]>([])
  /** true = 自动分配（任意站点任意广告位），false = 手工指定位。 */
  const autoMode = ref(true)
  const error = ref('')
  const saving = ref(false)

  async function load(current: string[] = []): Promise<void> {
    error.value = ''
    try {
      const all = await deps.listSlots()
      slots.value = all.filter((slot) => slot.status === 1)
      const kept = current.filter((code) => slots.value.some((slot) => slot.slotCode === code))
      selectedCodes.value = kept
      // 一条位都没配 = 自动分配（老数据与「不选投放位」都是这种状态）
      autoMode.value = kept.length === 0
    } catch (e) {
      error.value = messageOf(e)
    }
  }

  /** 切到自动分配时清空手配选择，避免「看起来选着位其实是自动」的歧义。 */
  function setAutoMode(value: boolean): void {
    autoMode.value = value
    if (value) {
      selectedCodes.value = []
    }
  }

  function siteOf(slotCode: string): string {
    return slots.value.find((slot) => slot.slotCode === slotCode)?.siteCode ?? ''
  }

  /** 同站点冲突时报一条提示并让新选择替换旧选择（永远保持「每站 1 位」）。 */
  function toggle(slotCode: string): void {
    autoMode.value = false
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
    // 不选投放位是合法配置：投全网任意站点任意广告位，不再拦「至少选一个位」
    const slotCodes = autoMode.value ? [] : [...selectedCodes.value]
    saving.value = true
    try {
      await deps.savePlacement(adId, { slotCodes, target })
      deps.notify('success', slotCodes.length === 0
        ? '已保存：不选投放位 = 任意站点任意广告位'
        : '投放应答规则已保存')
      return true
    } catch (e) {
      deps.notify('error', messageOf(e))
      return false
    } finally {
      saving.value = false
    }
  }

  return { slots, selectedCodes, autoMode, error, saving, load, setAutoMode, toggle, save, siteOf }
}

function messageOf(e: unknown): string {
  return e instanceof Error ? e.message : String(e)
}
