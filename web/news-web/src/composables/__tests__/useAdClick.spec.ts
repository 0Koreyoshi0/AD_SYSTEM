import { afterEach, describe, expect, it } from 'vitest'
import { adClickHref, resolveMallLoginBase } from '../useAdClick'

/** 模拟当前站点地址（窗口地址在 vitest 里是 http://localhost:3000）。 */
function setLocation(url: string): void {
  const parsed = new URL(url)
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: { origin: parsed.origin, protocol: parsed.protocol, hostname: parsed.hostname, port: parsed.port }
  })
}

afterEach(() => {
  setLocation('http://localhost:3000')
})

describe('useAdClick（图文站）', () => {
  it('云端未配置变量_按当前站点推导电商登录地址', () => {
    setLocation('http://43.142.11.3:8003/')
    expect(resolveMallLoginBase({})).toBe('http://43.142.11.3:8001')
  })

  it('本地未配置变量_仍是 127.0.0.1:5173', () => {
    setLocation('http://127.0.0.1:5175/')
    expect(resolveMallLoginBase({})).toBe('http://127.0.0.1:5173')
  })

  it('配置了 VITE_MALL_WEB_BASE_优先使用配置值', () => {
    setLocation('http://43.142.11.3:8003/')
    expect(resolveMallLoginBase({ VITE_MALL_WEB_BASE: 'http://43.142.11.3:8001/' })).toBe('http://43.142.11.3:8001')
  })

  it('未绑定_点击跳电商登录页并带 bindBack 回本站', () => {
    setLocation('http://43.142.11.3:8003/')
    const href = adClickHref('http://43.142.11.3:8001/product/6', '', 'http://43.142.11.3:8001')
    expect(href.startsWith('http://43.142.11.3:8001/login?')).toBe(true)
    const params = new URL(href).searchParams
    expect(params.get('redirect')).toBe('http://43.142.11.3:8001/product/6')
    expect(params.get('bindBack')).toBe('http://43.142.11.3:8003/bind-ad?to=http%3A%2F%2F43.142.11.3%3A8001%2Fproduct%2F6')
  })

  it('已绑定_直接跳落地页', () => {
    expect(adClickHref('http://43.142.11.3:8001/product/6', 'U100001')).toBe('http://43.142.11.3:8001/product/6')
  })
})
