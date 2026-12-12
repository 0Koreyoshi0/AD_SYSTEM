import { useAuth } from '../composables/useAuth'

/**
 * 前端不参与跨站签名。
 *
 * 签名（`X-Site-Code/X-Ts/X-Nonce/X-Sign`）只在**服务端之间**使用，密钥永远不进浏览器。
 * 浏览器侧能做的只是把全局 uid 透传给本站后端，由后端用自己的密钥去调平台。
 */
export function withUid(params: Record<string, unknown> = {}, uid?: string | null): Record<string, unknown> {
  return uid ? { ...params, uid } : { ...params }
}

/** 取当前登录用户的全局 uid（未登录返回 null）。 */
export function currentUid(): string | null {
  const { uid } = useAuth()
  return uid.value === '' ? null : uid.value
}
