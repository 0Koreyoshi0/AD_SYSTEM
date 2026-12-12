import { describe, expect, it, vi } from 'vitest'
import { useAudit, type AuditDeps } from '../useAudit'
import type { AdRow, PageView } from '../../api/admin'

function row(id: number, status = 'AUDITING'): AdRow {
  return {
    id,
    title: `广告${id}`,
    memberId: 2,
    creativeType: 'IMAGE',
    creativeUrl: '',
    landingUrl: '',
    billingType: 'CPM',
    bidPrice: 8.5,
    budgetTotal: 400,
    budgetRemaining: 400,
    status
  }
}

function fakeDeps(): AuditDeps & { auditSpy: ReturnType<typeof vi.fn>; notifySpy: ReturnType<typeof vi.fn> } {
  const auditSpy = vi.fn(async () => ({ adId: 1, status: 'ONLINE', auditAt: '' }))
  const notifySpy = vi.fn()
  const page = vi.fn(async (): Promise<PageView<AdRow>> => ({ records: [row(1), row(2)], total: 2, page: 1, size: 10 }))
  return { pageAds: page, auditAd: auditSpy as never, notify: notifySpy, auditSpy, notifySpy }
}

describe('useAudit', () => {
  it('reject_理由为空_不发请求并提示', async () => {
    const deps = fakeDeps()
    const audit = useAudit(deps)
    await audit.load()

    const ok = await audit.reject(1, '   ')

    expect(ok).toBe(false)
    expect(deps.auditSpy).not.toHaveBeenCalled()
    expect(deps.notifySpy).toHaveBeenCalledWith('warning', '驳回理由必填')
  })

  it('approve_点击通过_调用审核接口且pass为true', async () => {
    const deps = fakeDeps()
    const audit = useAudit(deps)
    await audit.load()

    await audit.approve(7)

    expect(deps.auditSpy).toHaveBeenCalledWith(7, true, '')
  })

  it('reject_填写理由_以pass为false提交理由', async () => {
    const deps = fakeDeps()
    const audit = useAudit(deps)
    await audit.load()

    const ok = await audit.reject(2, ' 素材含二维码 ')

    expect(ok).toBe(true)
    expect(deps.auditSpy).toHaveBeenCalledWith(2, false, '素材含二维码')
  })

  it('load_加载失败_保留空列表并记录错误', async () => {
    const deps = fakeDeps()
    deps.pageAds = (async () => {
      throw new Error('网络异常')
    }) as never
    const audit = useAudit(deps)

    await audit.load()

    expect(audit.rows.value).toEqual([])
    expect(audit.error.value).toBe('网络异常')
  })
})
