import axios, { type AxiosError, type AxiosInstance, type AxiosRequestConfig, type AxiosResponse } from 'axios'

/** 与后端 `com.adput.common.api.ApiResult` 对齐：HTTP 200 且 code=0 才算成功。 */
export interface ApiResult<T> {
  code: number
  msg: string
  data: T
  traceId?: string | null
}

/** 业务异常：code 来自统一错误码表，页面据此决定提示还是跳转。 */
export class BizError extends Error {
  readonly code: number

  constructor(code: number, message: string) {
    super(message)
    this.name = 'BizError'
    this.code = code
  }
}

const TOKEN_KEY = 'adput.token'

export function getToken(): string {
  try {
    return sessionStorage.getItem(TOKEN_KEY) ?? ''
  } catch {
    return ''
  }
}

export function setToken(token: string): void {
  sessionStorage.setItem(TOKEN_KEY, token)
}

export function clearToken(): void {
  sessionStorage.removeItem(TOKEN_KEY)
}

let onUnauthorized: () => void = () => {
  /* 各应用在 main.ts 里注入：清登录态 + 跳登录页 */
}

/** 允许各应用注入自己的 401 处理（清 token + 路由跳登录）。 */
export function setUnauthorizedHandler(handler: () => void): void {
  onUnauthorized = handler
}

export interface RequestClient {
  /** 暴露 axios 实例，测试注入 adapter、业务侧挂额外拦截器时用。 */
  instance: AxiosInstance
  get<T>(url: string, params?: Record<string, unknown>, config?: AxiosRequestConfig): Promise<T>
  post<T>(url: string, body?: unknown): Promise<T>
  put<T>(url: string, body?: unknown): Promise<T>
  del<T>(url: string, params?: Record<string, unknown>): Promise<T>
}

export function createRequest(baseURL: string): RequestClient {
  const instance = axios.create({ baseURL, timeout: 15000 })

  instance.interceptors.request.use((config) => {
    const token = getToken()
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  })

  instance.interceptors.response.use(
    (response) => {
      const body = response.data as ApiResult<unknown> | undefined
      if (body && typeof body.code === 'number' && body.code !== 0) {
        return Promise.reject(new BizError(body.code, body.msg))
      }
      return response
    },
    (error: AxiosError) => {
      const status = error.response?.status
      const body = error.response?.data as ApiResult<unknown> | undefined
      if (status === 401) {
        // 清 token 是客户端不变量，与调用方注入的跳转逻辑无关
        clearToken()
        onUnauthorized()
        return Promise.reject(new BizError(body?.code ?? 401, body?.msg ?? '登录已过期，请重新登录'))
      }
      return Promise.reject(new BizError(body?.code ?? status ?? 50001, body?.msg ?? error.message))
    }
  )

  function unwrap<T>(promise: Promise<AxiosResponse<ApiResult<T>>>): Promise<T> {
    return promise.then((response) => response.data.data)
  }

  return {
    instance,
    get: <T>(url: string, params?: Record<string, unknown>, config?: AxiosRequestConfig) =>
      unwrap<T>(instance.get<ApiResult<T>>(url, { ...config, params })),
    post: <T>(url: string, body?: unknown) => unwrap<T>(instance.post<ApiResult<T>>(url, body)),
    put: <T>(url: string, body?: unknown) => unwrap<T>(instance.put<ApiResult<T>>(url, body)),
    del: <T>(url: string, params?: Record<string, unknown>) =>
      unwrap<T>(instance.delete<ApiResult<T>>(url, { params }))
  }
}

/** 各应用默认实例，地址来自 `.env.development` 的 `VITE_API_BASE`。 */
export const request = createRequest(import.meta.env.VITE_API_BASE ?? '')
