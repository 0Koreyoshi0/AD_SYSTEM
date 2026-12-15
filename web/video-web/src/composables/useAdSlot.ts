import { ref, watch } from 'vue'
import { reportImpression, slotAds, type PrerollAd } from '../api/video'
import { useAuth } from './useAuth'

export type { PrerollAd }

export interface AdSlotDeps {
  uid: () => string
  fetchAds: (slotCode: string, uid: string, signal: AbortSignal) => Promise<{ fallback: boolean; ads: PrerollAd[] }>
  reportImpression: (adId: number, requestId: string) => Promise<unknown>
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
 * 短视频站贴片广告位。
 *
 * 与新闻站同一个契约，但降级语义不同：拿不到贴片时不显示任何广告（`fallback=true`），
 * 绝不用占位块打断视频播放。
 */
export function useAdSlot(slotCode: string, overrides: Partial<AdSlotDeps> = {}) {
  const deps: AdSlotDeps = {
    uid: () => useAuth().uid.value,
    fetchAds: (code, uid, signal) => slotAds(code, uid, signal),
    reportImpression: (adId, requestId) => reportImpression(adId, requestId),
    timeoutMs: DEFAULT_TIMEOUT,
    ...overrides
  }
  const ads = ref<PrerollAd[]>([])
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

  // 登录 / 切换账号后自动重新取数：未登录时 load 会在 uid 为空时直接短路，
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
