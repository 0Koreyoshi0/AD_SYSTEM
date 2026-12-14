import { describe, expect, it } from 'vitest'
import { AD_STATUS_TEXT, statusText } from '../adStatus'

describe('statusText 电商站广告状态中文展示', () => {
  it('statusText_七种状态_返回中文名称', () => {
    expect(statusText('DRAFT')).toBe('草稿')
    expect(statusText('AUDITING')).toBe('审核中')
    expect(statusText('ONLINE')).toBe('投放中')
    expect(statusText('REJECTED')).toBe('已驳回')
    expect(statusText('OFFLINE')).toBe('已下线')
    expect(statusText('EXHAUSTED')).toBe('预算耗尽')
    expect(statusText('EXPIRED')).toBe('已过期')
  })

  it('statusText_未知状态码_原样返回且空值给占位符', () => {
    expect(statusText('FROZEN')).toBe('FROZEN')
    expect(statusText(null)).toBe('—')
  })

  it('AD_STATUS_TEXT_覆盖后端状态机全部取值', () => {
    expect(Object.keys(AD_STATUS_TEXT)).toHaveLength(7)
  })
})
