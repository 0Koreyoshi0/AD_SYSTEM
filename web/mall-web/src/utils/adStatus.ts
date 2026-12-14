/**
 * 广告状态中文名。取值与后端 `ad-common` 的 {@code AdStatus} 一一对应，
 * 增减状态时必须同步这里，否则页面会把英文码直接暴露给用户。
 *
 * 说明：四个前端应用各自独立构建，不做跨应用共享包，故本文件与
 * platform-web 的 `src/utils/adStatus.ts` 内容一致；改一处时请同步另一处。
 */
export const AD_STATUS_TEXT: Record<string, string> = {
  DRAFT: '草稿',
  AUDITING: '审核中',
  ONLINE: '投放中',
  REJECTED: '已驳回',
  OFFLINE: '已下线',
  EXHAUSTED: '预算耗尽',
  EXPIRED: '已过期'
}

/**
 * 状态码 → 中文名。
 * - 大小写、首尾空格不敏感
 * - 未知状态码原样返回，便于发现新状态漏配
 * - 空值返回「—」，避免下拉框出现空白项
 */
export function statusText(code?: string | null): string {
  if (!code) {
    return '—'
  }
  const key = code.trim().toUpperCase()
  return AD_STATUS_TEXT[key] ?? key
}
