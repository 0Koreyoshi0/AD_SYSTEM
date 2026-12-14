import { computed, ref } from 'vue'
import { myAds, resubmitAd, type AdResubmitPayload, type MallAdView } from '../api/mall'

/** 只有已驳回/已下线的广告可以改完重新送审（对应后端 AdStatus 的 REJECTED / OFFLINE）。 */
const RESUBMIT_STATUS = ['REJECTED', 'OFFLINE']

export function canResubmit(status?: string | null): boolean {
  if (!status) {
    return false
  }
  return RESUBMIT_STATUS.includes(status.trim().toUpperCase())
}

/**
 * 我的广告：列表来自电商站接口（状态与审核结果由平台镜像），重投走同一条提交通道。
 *
 * <p>平台不会主动推送状态变化（跨站只有站点调平台 openapi 一个方向），
 * 所以页面可见时按 pollMs 轮询拉取，切回标签页也立即拉一次。</p>
 */
export function useMyAds(deps = { myAds, resubmitAd }, pollMs = 30_000) {
  const rows = ref<MallAdView[]>([])
  const loading = ref(false)
  const error = ref('')
  let timer: ReturnType<typeof setInterval> | null = null
  let onVisible: (() => void) | null = null

  const stale = computed(() => rows.value.some(row => row.stale))

  async function load(): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      rows.value = await deps.myAds()
    } catch (e) {
      error.value = e instanceof Error ? e.message : '加载失败'
      rows.value = []
    } finally {
      loading.value = false
    }
  }

  async function resubmit(payload: AdResubmitPayload): Promise<void> {
    await deps.resubmitAd(payload)
    await load()
  }

  function stopPolling(): void {
    if (timer !== null) {
      clearInterval(timer)
      timer = null
    }
    if (onVisible !== null && typeof document !== 'undefined') {
      document.removeEventListener('visibilitychange', onVisible)
      onVisible = null
    }
  }

  function startPolling(): void {
    stopPolling()
    timer = setInterval(() => {
      if (typeof document === 'undefined' || !document.hidden) {
        void load()
      }
    }, pollMs)
    if (typeof document !== 'undefined') {
      onVisible = () => {
        if (!document.hidden) {
          void load()
        }
      }
      document.addEventListener('visibilitychange', onVisible)
    }
  }

  return { rows, loading, error, stale, load, resubmit, startPolling, stopPolling }
}
