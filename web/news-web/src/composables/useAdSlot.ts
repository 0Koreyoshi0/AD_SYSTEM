import { ref, watch } from 'vue'
import { reportImpression, slotAds, type SlotAd } from '../api/news'
import { useAuth } from './useAuth'

export type { SlotAd }

export interface AdSlotDeps {
  /** 当前登录用户的全局 uid；没有 uid 就不请求平台（Review Focus #1）。 */
  uid: () => string
  fetchAds: (slotCode: string, uid: string, signal: AbortSignal) => Promise<{ fallback: boolean; ads: SlotAd[] }>
  reportImpression: (adId: number, requestId: string) => Promise<unknown>
  /** 超时阈值，默认 3 秒（Review Focus #2）。 */
  timeoutMs?: number
}

const DEFAULT_TIMEOUT = 3000

function uuid(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `req-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

/**
 * 广告位取数与曝光上报。
 *
 * - 没有 uid：不发请求，直接 `fallback=true` 显示占位（无画像硬投只会浪费预算）
 * - 超过 3 秒未返回：中断请求并降级，页面绝不因为广告而卡住
 * - 曝光上报：同一广告只报一次，失败静默（媒体站不能因为平台抖动影响阅读）
 */
export function useAdSlot(slotCode: string, overrides: Partial<AdSlotDeps> = {}) {
  const deps: AdSlotDeps = {
    uid: () => useAuth().uid.value,
    fetchAds: (code, uid, signal) => slotAds(code, uid, signal),
    reportImpression: (adId, requestId) => reportImpression(adId, requestId),
    timeoutMs: DEFAULT_TIMEOUT,
    ...overrides
  }
  const ads = ref<SlotAd[]>([])
  const loading = ref(false)
  const fallback = ref(false)
  const requestId = ref('')
  const reported = new Set<number>()

  async function load(): Promise<void> {
    const uid = deps.uid()
    requestId.value = uuid()
    if (!uid) {
      ads.value = []
      fallback.value = true
      return
    }
    const controller = new AbortController()
    const timer = setTimeout(() => controller.abort(), deps.timeoutMs ?? DEFAULT_TIMEOUT)
    loading.value = true
    try {
      const view = await deps.fetchAds(slotCode, uid, controller.signal)
      ads.value = view.ads ?? []
      fallback.value = view.fallback
    } catch {
      ads.value = []
      fallback.value = true
    } finally {
      clearTimeout(timer)
      loading.value = false
    }
  }

  /** 元素进入可视区域时调用；同一广告重复调用只上报一次。 */
  async function onVisible(adId: number): Promise<void> {
    if (reported.has(adId)) {
      return
    }
    reported.add(adId)
    try {
      await deps.reportImpression(adId, requestId.value)
    } catch {
      /* 曝光上报失败静默 */
    }
  }

  // 登录 / 切换账号后自动重新取数：未登录时 load 在 uid 为空时直接短路，
  // 而登录发生在另一个路由，组件不会重新挂载，不监听就只能手动刷新页面。
  watch(
    () => deps.uid(),
    (next, prev) => {
      if (next && next !== prev) {
        void load()
      }
    }
  )

  return { ads, loading, fallback, requestId, load, onVisible }
}
