/**
 * 广告点击地址：媒体站账号已绑定电商账号时直接跳落地页；未绑定时跳电商登录页，
 * 登录成功后由电商站把请求转回本站的绑定路由，完成绑定再跳到商品详情。
 *
 * 电商站地址不能写死（本地是 http://127.0.0.1:5173，云端是公网地址，
 * 例如 http://43.142.11.3:8001）。优先级：
 *   1. VITE_MALL_WEB_BASE（构建时 .env.production 注入，部署时填公网地址）；
 *   2. 未配置时按当前站点地址推导：换掉端口，保留本机/域名，
 *      本地 news(5175)->mall(5173)，云端 news(8003)->mall(8001)。
 *
 * 文案约定：电商登录页识别 `bindBack`（本站绑定路由）与 `redirect`（广告落地页）。
 */
export function resolveMallLoginBase(
  env: Record<string, string | undefined> = import.meta.env as unknown as Record<string, string | undefined>
): string {
  const configured = env.VITE_MALL_WEB_BASE?.trim()
  if (configured) {
    return configured.replace(/\/+$/, '')
  }
  const { protocol, hostname, port } = window.location
  if (port === '5175') {
    return `${protocol}//${hostname}:5173`
  }
  if (port === '8003') {
    return `${protocol}//${hostname}:8001`
  }
  return port ? `${protocol}//${hostname}:5173` : `${protocol}//${hostname}`
}

export function adClickHref(landingUrl: string, boundUid: string, mallLoginBase = ''): string {
  if (boundUid) {
    return landingUrl
  }
  const bindBack = `${window.location.origin}/bind-ad?to=${encodeURIComponent(landingUrl)}`
  const params = new URLSearchParams({ redirect: landingUrl, bindBack })
  const base = mallLoginBase || resolveMallLoginBase()
  return `${base}/login?${params.toString()}`
}
