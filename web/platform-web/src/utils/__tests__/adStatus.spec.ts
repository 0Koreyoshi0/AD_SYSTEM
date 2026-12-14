import { describe, expect, it } from 'vitest'
import { AD_STATUS_TEXT, statusText } from '../adStatus'

describe('statusText 广告状态中文展示', () => {
  it('statusText_七种状态_返回中文名称', () => {
    expect(statusText('DRAFT')).toBe('草稿')
    expect(statusText('AUDITING')).toBe('审核中')
    expect(statusText('ONLINE')).toBe('投放中')
    expect(statusText('REJECTED')).toBe('已驳回')
    expect(statusText('OFFLINE')).toBe('已下线')
    expect(statusText('EXHAUSTED')).toBe('预算耗尽')
    expect(statusText('EXPIRED')).toBe('已过期')
  })

  it('statusText_小写状态码_仍返回中文名称', () => {
    expect(statusText('offline')).toBe('已下线')
    expect(statusText(' Online ')).toBe('投放中')
  })

  it('statusText_未知状态码_原样返回', () => {
    expect(statusText('FROZEN')).toBe('FROZEN')
  })

  it('statusText_空值_返回占位符', () => {
    expect(statusText(null)).toBe('—')
    expect(statusText(undefined)).toBe('—')
    expect(statusText('')).toBe('—')
  })

  it('AD_STATUS_TEXT_覆盖后端状态机全部取值', () => {
    expect(Object.keys(AD_STATUS_TEXT)).toEqual([
      'DRAFT',
      'AUDITING',
      'ONLINE',
      'REJECTED',
      'OFFLINE',
      'EXHAUSTED',
      'EXPIRED'
    ])
  })
})
