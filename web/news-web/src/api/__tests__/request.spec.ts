import { AxiosError, type AxiosAdapter } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  BizError,
  createRequest,
  getToken,
  setToken,
  setUnauthorizedHandler
} from '../request'

/** 统一响应体约定：HTTP 200 + code=0 才是成功。 */
function okAdapter(body: unknown): AxiosAdapter {
  return async (config) => ({ data: body, status: 200, statusText: 'OK', headers: {}, config })
}

function errorAdapter(status: number, body: unknown): AxiosAdapter {
  return async (config) => {
    throw new AxiosError('request failed', 'ERR_BAD_RESPONSE', config, undefined, {
      data: body,
      status,
      statusText: '',
      headers: {},
      config
    })
  }
}

describe('api/request', () => {
  beforeEach(() => {
    sessionStorage.clear()
    setUnauthorizedHandler(() => {})
  })

  it('get_业务码非0_抛出BizError', async () => {
    const client = createRequest('http://test.local')
    client.instance.defaults.adapter = okAdapter({ code: 40001, msg: '预算不能低于 10 元', data: null })

    await expect(client.get('/api/mall/ad')).rejects.toMatchObject({
      name: 'BizError',
      code: 40001,
      message: '预算不能低于 10 元'
    })
  })

  it('get_401_清除token并回调未登录处理', async () => {
    setToken('tk-existed')
    const onUnauthorized = vi.fn()
    setUnauthorizedHandler(onUnauthorized)
    const client = createRequest('http://test.local')
    client.instance.defaults.adapter = errorAdapter(401, { code: 40101, msg: '登录已过期' })

    await expect(client.get('/api/mall/ad')).rejects.toBeInstanceOf(BizError)
    expect(getToken()).toBe('')
    expect(onUnauthorized).toHaveBeenCalledTimes(1)
  })

  it('get_业务码为0_返回data字段', async () => {
    const client = createRequest('http://test.local')
    client.instance.defaults.adapter = okAdapter({ code: 0, msg: '成功', data: { id: 7 } })

    await expect(client.get<{ id: number }>('/api/mall/ad/7')).resolves.toEqual({ id: 7 })
  })

  it('post_token存在_带上Authorization头', async () => {
    setToken('tk-abc')
    const client = createRequest('http://test.local')
    let seen = ''
    client.instance.defaults.adapter = async (config) => {
      seen = String(config.headers?.Authorization ?? '')
      return { data: { code: 0, msg: '成功', data: null }, status: 200, statusText: 'OK', headers: {}, config }
    }

    await client.post('/api/mall/ad', { title: 'x' })
    expect(seen).toBe('Bearer tk-abc')
  })
})
