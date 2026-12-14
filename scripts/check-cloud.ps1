# 云端（或任意已部署环境）接口冒烟：登录四角色、验 v1.1 新接口与角色隔离。
# 用法：scripts\check-cloud.cmd                        （默认打 http://43.142.11.3:8002）
#       scripts\check-cloud.cmd -Base http://127.0.0.1:8081
# 说明：
#   1) Origin 头必须带 —— 浏览器会带，服务端 CORS 白名单按它判断，不带测不出跨域问题；
#   2) 统一走 curl.exe（-o 落文件 + -w 取状态码）：比 Invoke-WebRequest 稳，
#      PS 5.1 下既避免 splat 中断脚本的坑，也避免内联 JSON 被参数解析吃掉引号。
param(
    [string]$Base = 'http://43.142.11.3:8002',
    [string]$Password = 'Admin@123'
)
$ErrorActionPreference = 'Stop'

$script:failures = 0
$script:origin = $Base
$script:work = Join-Path (Split-Path -Parent $PSScriptRoot) 'logs\cloud-check'
if (-not (Test-Path $script:work)) { New-Item -ItemType Directory -Force -Path $script:work | Out-Null }

function Check([string]$name, [bool]$ok, [string]$detail) {
    if ($ok) {
        Write-Host ("  PASS {0}  {1}" -f $name, $detail)
    } else {
        Write-Host ("  FAIL {0}  {1}" -f $name, $detail)
        $script:failures++
    }
}

function Invoke-Api {
    param([string]$Method, [string]$Path, [string]$Token = '', $Body = $null)
    $bodyFile = Join-Path $script:work 'body.json'
    $outFile = Join-Path $script:work 'resp.json'
    $curlArgs = @('-s', '-S', '--max-time', '20', '-X', $Method,
        '-H', ('Origin: ' + $script:origin),
        '-H', 'Content-Type: application/json; charset=utf-8',
        '-o', $outFile, '-w', '%{http_code}')
    if ($Token) { $curlArgs += @('-H', ('Authorization: Bearer ' + $Token)) }
    if ($null -ne $Body) {
        $json = ($Body | ConvertTo-Json -Depth 6 -Compress)
        [System.IO.File]::WriteAllText($bodyFile, $json, (New-Object System.Text.UTF8Encoding($false)))
        $curlArgs += @('--data-binary', ('@' + $bodyFile))
    }
    $curlArgs += ($script:origin + $Path)
    $status = & curl.exe @curlArgs
    $text = ''
    if (Test-Path $outFile) { $text = [System.IO.File]::ReadAllText($outFile) }
    $parsed = $null
    if ($text) { try { $parsed = $text | ConvertFrom-Json } catch { } }
    return [pscustomobject]@{ status = [int]$status; json = $parsed; raw = $text }
}

function Login([string]$user) {
    $r = Invoke-Api -Method 'POST' -Path '/api/auth/login' -Body @{ username = $user; password = $Password }
    $token = ''
    if ($r.json -and $r.json.data) { $token = $r.json.data.token }
    return [pscustomobject]@{ status = $r.status; code = $(if ($r.json) { $r.json.code } else { -1 }); token = $token }
}

Write-Host ("=== 云端冒烟 target={0} ===" -f $script:origin)

# ---------- 1. 四角色登录 ----------
Write-Host '[1] 登录四角色（带 Origin，验 CORS 白名单）'
$tokens = @{}
foreach ($u in @('admin', 'advertiser1', 'publisher1', 'publisher2')) {
    $r = Login $u
    $ok = ($r.status -eq 200 -and $r.code -eq 0 -and $r.token.Length -gt 20)
    Check ('login.' + $u) $ok ("http={0} code={1}" -f $r.status, $r.code)
    $tokens[$u] = $r.token
}

# ---------- 2. 广告主：可选广告位目录（v1.1 新接口 + 新种子） ----------
Write-Host '[2] 广告主视角（PA6 广告位目录 / PA4 分站数据）'
$slots = Invoke-Api -Method 'GET' -Path '/api/advertiser/slots' -Token $tokens['advertiser1']
$codes = @()
$siteCodes = @()
if ($slots.json.data) {
    $codes = @($slots.json.data | ForEach-Object { $_.slotCode })
    $siteCodes = @($slots.json.data | ForEach-Object { $_.siteCode } | Sort-Object -Unique)
}
Check 'advertiser.slots' ($slots.json.code -eq 0 -and $codes.Count -eq 4) ("code={0} slots={1}" -f $slots.json.code, ($codes -join ','))
Check 'advertiser.slots.sites' ($siteCodes.Count -eq 2) ("sites={0}" -f ($siteCodes -join ','))
$stat = Invoke-Api -Method 'GET' -Path '/api/advertiser/stat' -Token $tokens['advertiser1']
$siteCount = -1
if ($stat.json -and $stat.json.data -and $null -ne $stat.json.data.sites) { $siteCount = @($stat.json.data.sites).Count }
Check 'advertiser.stat' ($stat.json.code -eq 0 -and $siteCount -ge 0) ("code={0} sites={1}" -f $stat.json.code, $siteCount)

# ---------- 3. 媒体：只看得到自己站点 ----------
Write-Host '[3] 媒体视角（PB1 广告位范围 / PB3 分位数据 / PB4 结算单）'
foreach ($pair in @(@('publisher1', 'news'), @('publisher2', 'video'))) {
    $user = $pair[0]
    $site = $pair[1]
    $mine = Invoke-Api -Method 'GET' -Path '/api/publisher/slots' -Token $tokens[$user]
    $mineCodes = @()
    if ($mine.json.data) { $mineCodes = @($mine.json.data | ForEach-Object { $_.slotCode }) }
    $foreign = @($mineCodes | Where-Object { $_ -notlike ($site + '_*') })
    Check ('publisher.' + $user + '.slots') ($mine.json.code -eq 0 -and $mineCodes.Count -gt 0 -and $foreign.Count -eq 0) `
        ("code={0} slots={1} foreign={2}" -f $mine.json.code, ($mineCodes -join ','), ($foreign -join ','))
}
$pstat = Invoke-Api -Method 'GET' -Path '/api/publisher/stat' -Token $tokens['publisher1']
$hasRate = ($pstat.json -and $pstat.json.data -and $null -ne $pstat.json.data.unfilledRate)
Check 'publisher.stat' ($pstat.json.code -eq 0 -and $hasRate) ("code={0} requests={1} unfilledRate={2}" -f $pstat.json.code, $pstat.json.data.requests, $pstat.json.data.unfilledRate)
$settle = Invoke-Api -Method 'GET' -Path '/api/publisher/settlement' -Token $tokens['publisher1']
Check 'publisher.settlement' ($settle.json.code -eq 0) ("code={0} total={1}" -f $settle.json.code, $settle.json.data.total)

# ---------- 4. 角色隔离 ----------
Write-Host '[4] 角色隔离（跨角色必须 40301）'
$cross1 = Invoke-Api -Method 'GET' -Path '/api/advertiser/ad/page' -Token $tokens['publisher1']
Check 'cross.publisher-to-advertiser' ($cross1.json.code -eq 40301) ("http={0} code={1}" -f $cross1.status, $cross1.json.code)
$cross2 = Invoke-Api -Method 'GET' -Path '/api/publisher/slots' -Token $tokens['advertiser1']
Check 'cross.advertiser-to-publisher' ($cross2.json.code -eq 40301) ("http={0} code={1}" -f $cross2.status, $cross2.json.code)
$cross3 = Invoke-Api -Method 'GET' -Path '/api/admin/ad/page' -Token $tokens['advertiser1']
Check 'cross.advertiser-to-admin' ($cross3.json.code -eq 40301) ("http={0} code={1}" -f $cross3.status, $cross3.json.code)

# ---------- 5. 管理端仍正常 ----------
Write-Host '[5] 管理端回归'
$admin = Invoke-Api -Method 'GET' -Path '/api/admin/ad/page?page=1&size=5' -Token $tokens['admin']
$total = -1
if ($admin.json -and $admin.json.data) { $total = $admin.json.data.total }
Check 'admin.ad.page' ($admin.json.code -eq 0) ("code={0} total={1}" -f $admin.json.code, $total)

Write-Host ''
if ($script:failures -gt 0) {
    Write-Host ("CLOUD_CHECK_FAILED failures={0}" -f $script:failures)
    exit 1
}
Write-Host 'CLOUD_CHECK_PASSED'
exit 0
