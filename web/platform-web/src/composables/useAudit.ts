import { ref } from 'vue'
import { auditAd as realAuditAd, pageAds as realPageAds, type AdRow, type PageView } from '../api/admin'

export type NotifyLevel = 'success' | 'warning' | 'error'
export type Notify = (level: NotifyLevel, message: string) => void

/** 依赖注入点：页面传真实接口，单测传假实现，避免为了测试去搭 Element Plus 组件树。 */
export interface AuditDeps {
  pageAds: (status?: string) => Promise<PageView<AdRow>>
  auditAd: (adId: number, pass: boolean, reason?: string) => Promise<unknown>
  notify: Notify
}

const defaultDeps: AuditDeps = {
  pageAds: (status) => realPageAds(status),
  auditAd: (adId, pass, reason) => realAuditAd(adId, pass, reason),
  notify: () => {}
}

/** 审核页逻辑：待审列表加载、通过、驳回（理由必填，前端与后端 40001 双保险）。 */
export function useAudit(overrides: Partial<AuditDeps> = {}) {
  const deps: AuditDeps = { ...defaultDeps, ...overrides }
  const rows = ref<AdRow[]>([])
  const loading = ref(false)
  const error = ref('')

  async function load(status = 'AUDITING'): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      const page = await deps.pageAds(status)
      rows.value = page.records
    } catch (e) {
      rows.value = []
      error.value = e instanceof Error ? e.message : String(e)
    } finally {
      loading.value = false
    }
  }

  async function approve(adId: number): Promise<void> {
    await deps.auditAd(adId, true, '')
    deps.notify('success', '已通过')
    await load()
  }

  async function reject(adId: number, reason: string): Promise<boolean> {
    const trimmed = (reason ?? '').trim()
    if (trimmed === '') {
      deps.notify('warning', '驳回理由必填')
      return false
    }
    await deps.auditAd(adId, false, trimmed)
    deps.notify('success', '已驳回')
    await load()
    return true
  }

  return { rows, loading, error, load, approve, reject }
}
