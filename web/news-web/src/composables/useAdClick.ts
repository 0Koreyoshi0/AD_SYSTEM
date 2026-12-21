/**
 * 广告点击地址：媒体站账号已绑定电商账号时直接跳落地页；未绑定时跳电商登录页，
 * 登录成功后由电商站把请求转回本站的绑定路由，完成绑定再跳到商品详情。
 *
 * 文案约定：电商登录页识别 `bindBack`（本站绑定路由）与 `redirect`（广告落地页）。
 */
export function adClickHref(landingUrl: string, boundUid: string, mallLoginBase = 'http://127.0.0.1:5173'): string {
  if (boundUid) {
    return landingUrl
  }
  const bindBack = `${window.location.origin}/bind-ad?to=${encodeURIComponent(landingUrl)}`
  const params = new URLSearchParams({ redirect: landingUrl, bindBack })
  return `${mallLoginBase}/login?${params.toString()}`
}
