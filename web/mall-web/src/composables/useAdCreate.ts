import { reactive, ref } from 'vue'
import { createAd, type AdSubmitPayload, type MallAdView } from '../api/mall'

export type { AdSubmitPayload } from '../api/mall'

export type NotifyLevel = 'success' | 'warning' | 'error'
export type Notify = (level: NotifyLevel, message: string) => void

export interface AdCreateDeps {
  submit: (payload: AdSubmitPayload) => Promise<MallAdView>
  notify: Notify
  onSuccess: () => void
}

const MIN_BUDGET = 10

function todayPlus(days: number): string {
  const d = new Date(Date.now() + days * 24 * 3600 * 1000)
  return d.toISOString().slice(0, 10) + 'T00:00:00'
}

export interface AdFormModel {
  title: string
  description: string
  creativeType: string
  creativeUrl: string
  landingUrl: string
  billingType: string
  bidPrice: number
  budgetTotal: number
  scheduleStart: string
  scheduleEnd: string
  categoryIds: string
  keywords: string
  regions: string
  hours: string
}

function emptyModel(): AdFormModel {
  return {
    title: '',
    description: '',
    creativeType: 'IMAGE',
    creativeUrl: '',
    landingUrl: '',
    billingType: 'CPM',
    bidPrice: 8,
    budgetTotal: 100,
    scheduleStart: todayPlus(0),
    scheduleEnd: todayPlus(7),
    categoryIds: '',
    keywords: '',
    regions: '',
    hours: ''
  }
}

function splitCsv(value: string): string[] {
  return value
    .split(/[,，\s]+/)
    .map((item) => item.trim())
    .filter((item) => item !== '')
}

/** 发布广告：前端先做与后端一致的校验，避免把明显非法的表单发到平台再吃 40001。 */
export function useAdCreate(overrides: Partial<AdCreateDeps> = {}) {
  const deps: AdCreateDeps = {
    submit: (payload) => createAd(payload),
    notify: () => {},
    onSuccess: () => {},
    ...overrides
  }
  const model = reactive<AdFormModel>(emptyModel())
  const submitting = ref(false)

  function reset(): void {
    Object.assign(model, emptyModel())
  }

  function toPayload(): AdSubmitPayload {
    return {
      title: model.title.trim(),
      description: model.description.trim(),
      creativeType: model.creativeType,
      creativeUrl: model.creativeUrl.trim(),
      landingUrl: model.landingUrl.trim(),
      billingType: model.billingType,
      bidPrice: model.bidPrice,
      budgetTotal: model.budgetTotal,
      scheduleStart: model.scheduleStart,
      scheduleEnd: model.scheduleEnd,
      target: {
        categoryIds: splitCsv(model.categoryIds).map((item) => Number(item)).filter((n) => !Number.isNaN(n)),
        keywords: splitCsv(model.keywords),
        regions: splitCsv(model.regions),
        hours: splitCsv(model.hours).map((item) => Number(item)).filter((n) => !Number.isNaN(n))
      }
    }
  }

  async function submitForm(): Promise<boolean> {
    if (model.title.trim() === '') {
      deps.notify('warning', '标题必填')
      return false
    }
    if (model.budgetTotal < MIN_BUDGET) {
      deps.notify('warning', `预算不能低于 ${MIN_BUDGET} 元`)
      return false
    }
    if (model.bidPrice <= 0) {
      deps.notify('warning', '出价必须大于 0')
      return false
    }
    submitting.value = true
    try {
      await deps.submit(toPayload())
      deps.notify('success', '已提交，等待平台审核')
      deps.onSuccess()
      return true
    } catch (e) {
      deps.notify('error', e instanceof Error ? e.message : '提交失败')
      return false
    } finally {
      submitting.value = false
    }
  }

  return { model, submitting, reset, submitForm, toPayload }
}
