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

/** 我的广告：列表来自电商站接口（状态与审核结果由平台镜像），重投走同一条提交通道。 */
export function useMyAds(deps = { myAds, resubmitAd }) {
  const rows = ref<MallAdView[]>([])
  const loading = ref(false)
  const error = ref('')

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

  return { rows, loading, error, stale, load, resubmit }
}
