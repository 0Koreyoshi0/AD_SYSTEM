import { describe, expect, it, vi } from 'vitest'
import { useAdCreate, type AdCreateDeps, type AdSubmitPayload } from '../useAdCreate'

interface FakeDeps extends Partial<AdCreateDeps> {
  submitSpy: ReturnType<typeof vi.fn>
  notifySpy: ReturnType<typeof vi.fn>
  successSpy: ReturnType<typeof vi.fn>
}

function fakeDeps(): FakeDeps {
  const submitSpy = vi.fn(async (_payload: AdSubmitPayload) => ({ id: 11, status: 'AUDITING' }))
  const notifySpy = vi.fn()
  const successSpy = vi.fn()
  return { submit: submitSpy as never, notify: notifySpy, onSuccess: successSpy, submitSpy, notifySpy, successSpy }
}

describe('useAdCreate', () => {
  it('submit_预算低于10_前端拦截并提示', async () => {
    const deps = fakeDeps()
    const form = useAdCreate(deps)
    form.model.title = '旗舰手机推广'
    form.model.bidPrice = 8
    form.model.budgetTotal = 9.99

    const ok = await form.submitForm()

    expect(ok).toBe(false)
    expect(deps.submitSpy).not.toHaveBeenCalled()
    expect(deps.notifySpy).toHaveBeenCalledWith('warning', '预算不能低于 10 元')
  })

  it('submit_提交成功_调用接口并触发跳转', async () => {
    const deps = fakeDeps()
    const form = useAdCreate(deps)
    form.model.title = '旗舰手机推广'
    form.model.bidPrice = 8
    form.model.budgetTotal = 100
    form.model.landingUrl = 'http://127.0.0.1:8080/product/1'
    form.model.creativeUrl = 'https://picsum.photos/seed/x/300/250'

    const ok = await form.submitForm()

    expect(ok).toBe(true)
    expect(deps.submitSpy).toHaveBeenCalledTimes(1)
    expect(deps.successSpy).toHaveBeenCalledTimes(1)
  })

  it('submit_标题为空_不发请求', async () => {
    const deps = fakeDeps()
    const form = useAdCreate(deps)
    form.model.title = '   '
    form.model.budgetTotal = 100

    const ok = await form.submitForm()

    expect(ok).toBe(false)
    expect(deps.submitSpy).not.toHaveBeenCalled()
    expect(deps.notifySpy).toHaveBeenCalledWith('warning', '标题必填')
  })

  it('submit_类目与关键词为空_定向字段传空列表', async () => {
    const deps = fakeDeps()
    const form = useAdCreate(deps)
    form.model.title = '无定向广告'
    form.model.bidPrice = 5
    form.model.budgetTotal = 50

    await form.submitForm()

    const payload = deps.submitSpy.mock.calls[0][0] as AdSubmitPayload
    expect(payload.target).toEqual({ categoryIds: [], keywords: [], regions: [], hours: [] })
  })

  it('submit_没选投放位_照常提交且载荷不带投放位', async () => {
    const deps = fakeDeps()
    const form = useAdCreate(deps)
    // 电商站提交表单本来就没有投放位字段：不选 = 任意站点任意广告位
    form.model.title = '没选投放位也能投'
    form.model.bidPrice = 8
    form.model.budgetTotal = 100
    form.model.creativeUrl = 'https://picsum.photos/seed/y/300/250'
    form.model.landingUrl = 'http://127.0.0.1:8080/product/1'

    const ok = await form.submitForm()

    expect(ok).toBe(true)
    const payload = deps.submitSpy.mock.calls[0][0] as AdSubmitPayload
    expect(Object.prototype.hasOwnProperty.call(payload, 'slotCodes')).toBe(false)
    expect(deps.notifySpy).toHaveBeenCalledWith('success', '已提交，等待平台审核')
  })
})
