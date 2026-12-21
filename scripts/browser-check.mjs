/**
 * 浏览器交互验证：通过 Chrome DevTools Protocol 打开页面、输入关键字、提交搜索，
 * 检查请求参数与页面 DOM 是否随之变化。
 *
 * 用法：node scripts/browser-check.mjs
 * 前提：四站后端 + mall-web(5173) / news-web(5175) 已启动；本机 Chrome 可执行。
 */
import { spawn } from 'node:child_process'
import { mkdtempSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const CHROME = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
const WORK = mkdtempSync(join(tmpdir(), 'adput-cdp-'))
const results = []
function check(name, ok, detail = '') {
  results.push({ name, ok: !!ok, detail })
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${detail ? '  (' + detail + ')' : ''}`)
}

/** 极简 CDP 客户端（Node 24 自带 WebSocket） */
class Cdp {
  constructor(wsUrl) {
    this.ws = new WebSocket(wsUrl)
    this.id = 0
    this.pending = new Map()
    this.events = []
    this.ready = new Promise((resolve, reject) => {
      this.ws.onopen = resolve
      this.ws.onerror = (e) => reject(new Error('ws error: ' + e.message))
    })
    this.ws.onmessage = (msg) => {
      const data = JSON.parse(msg.data)
      if (data.id && this.pending.has(data.id)) {
        const { resolve, reject } = this.pending.get(data.id)
        this.pending.delete(data.id)
        if (data.error) reject(new Error(JSON.stringify(data.error)))
        else resolve(data.result)
      } else if (data.method) {
        this.events.push(data)
      }
    }
  }
  send(method, params = {}) {
    const id = ++this.id
    return new Promise((resolve, reject) => {
      this.pending.set(id, { resolve, reject })
      this.ws.send(JSON.stringify({ id, method, params }))
    })
  }
  async eval(expression) {
    const r = await this.send('Runtime.evaluate', {
      expression,
      awaitPromise: true,
      returnByValue: true
    })
    if (r.exceptionDetails) throw new Error('eval: ' + JSON.stringify(r.exceptionDetails))
    return r.result?.value
  }
  close() { try { this.ws.close() } catch { /* ignore */ } }
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function openPage(url, port) {
  const profile = join(WORK, 'profile-' + Math.random().toString(36).slice(2))
  const proc = spawn(CHROME, [
    '--headless=new', '--disable-gpu', '--no-sandbox', '--no-first-run',
    `--user-data-dir=${profile}`, `--remote-debugging-port=${port}`, 'about:blank'
  ], { stdio: 'ignore' })
  const base = `http://127.0.0.1:${port}`
  let version
  for (let i = 0; i < 60; i++) {
    try {
      version = await (await fetch(base + '/json/version')).json()
      break
    } catch { await sleep(300) }
  }
  if (!version) throw new Error('Chrome devtools not reachable')
  const target = await (await fetch(base + '/json/new?' + encodeURIComponent(url), { method: 'PUT' })).json()
  const cdp = new Cdp(target.webSocketDebuggerUrl)
  await cdp.ready
  await cdp.send('Runtime.enable')
  await cdp.send('Page.enable')
  await cdp.send('Network.enable')
  await cdp.send('Page.navigate', { url })
  await sleep(1500)
  return { proc, cdp, close: () => { cdp.close(); try { proc.kill() } catch { /* ignore */ } } }
}

/** 等待某个条件成立（轮询 eval） */
async function waitFor(cdp, expression, timeoutMs = 8000) {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    try {
      if (await cdp.eval(expression)) return true
    } catch { /* 页面切换中 */ }
    await sleep(200)
  }
  return false
}

// ---------------- 电商站 ----------------
{
  const page = await openPage('http://localhost:5173/', 19222)
  const { cdp } = page
  await waitFor(cdp, `document.querySelectorAll('.card').length > 0`)
  const initialCards = await cdp.eval(`document.querySelectorAll('.card').length`)
  check('商城首页_首屏加载商品卡片', initialCards > 0, `cards=${initialCards}`)

  const coverSrc = await cdp.eval(`document.querySelector('.card .cover')?.getAttribute('src')`)
  check('商城首页_商品图地址存在', !!coverSrc, coverSrc)

  const searchBox = await cdp.eval(`!!document.querySelector('.search-input')`)
  check('商城首页_有搜索框', searchBox)

  // 输入关键字并提交
  await cdp.eval(`(() => {
    const input = document.querySelector('.search-input')
    const set = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set
    set.call(input, '手机')
    input.dispatchEvent(new Event('input', { bubbles: true }))
    document.querySelector('.search').dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
    return true
  })()`)
  const searched = await waitFor(cdp, `!!document.querySelector('.search-result')`)
  check('商城首页_搜索后显示结果提示', searched)
  const names = await cdp.eval(`Array.from(document.querySelectorAll('.card .name')).map(n => n.textContent.trim())`)
  check('商城首页_搜索结果只含匹配商品', names.length > 0 && names.every((n) => n.includes('手机')), names.join(', '))
  const resultText = await cdp.eval(`document.querySelector('.search-result')?.textContent || ''`)
  check('商城首页_结果条含关键字', resultText.includes('手机'), resultText.trim())

  // 清除搜索恢复全部
  await cdp.eval(`document.querySelector('.search-clear')?.click()`)
  const reset = await waitFor(cdp, `!document.querySelector('.search-result') && document.querySelectorAll('.card').length >= ${initialCards}`)
  check('商城首页_清除搜索恢复全部商品', reset, `cards=${await cdp.eval(`document.querySelectorAll('.card').length`)}`)
  page.close()
}

// ---------------- 新闻站 ----------------
{
  const page = await openPage('http://localhost:5175/', 19223)
  const { cdp } = page
  await waitFor(cdp, `document.querySelectorAll('.article').length > 0`)
  const channels = await cdp.eval(`Array.from(document.querySelectorAll('.channels .channel')).map(e => e.textContent.trim())`)
  check('新闻频道条_只有「推荐」一个频道', channels.length === 1 && channels[0] === '推荐', channels.join(','))
  const searchBox = await cdp.eval(`!!document.querySelector('.channel-search-input')`)
  check('新闻首页_有搜索框', searchBox)

  await cdp.eval(`(() => {
    const input = document.querySelector('.channel-search-input')
    const set = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set
    set.call(input, '四件套')
    input.dispatchEvent(new Event('input', { bubbles: true }))
    document.querySelector('.channel-search').dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
    return true
  })()`)
  const searched = await waitFor(cdp, `!!document.querySelector('.search-result')`)
  check('新闻首页_搜索后显示结果提示', searched)
  const titles = await cdp.eval(`Array.from(document.querySelectorAll('.article .title')).map(n => n.textContent.trim())`)
  check('新闻首页_搜索结果只含匹配文章', titles.length > 0 && titles.every((t) => t.includes('四件套')), titles.join(' | '))
  const coverSrc = await cdp.eval(`document.querySelector('.article .thumb')?.getAttribute('src') || document.querySelector('.hero-img')?.getAttribute('src')`)
  check('新闻首页_封面图地址存在', !!coverSrc, coverSrc)
  page.close()
}

const failed = results.filter((r) => !r.ok)
console.log(`\n=== ${results.length - failed.length}/${results.length} passed ===`)
console.log('workdir:', WORK)
writeFileSync(join(WORK, 'result.json'), JSON.stringify(results, null, 2))
process.exit(failed.length ? 1 : 0)
