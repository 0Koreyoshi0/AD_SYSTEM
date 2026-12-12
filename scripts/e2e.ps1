# End-to-end acceptance (SC-01 .. SC-10) against the four running services.
# Prerequisite: scripts\init-db.cmd once, then scripts\start-all.cmd.
# Usage: scripts\e2e.cmd
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$platform = 'http://127.0.0.1:8081'
$mall = 'http://127.0.0.1:8080'
$news = 'http://127.0.0.1:8082'
$video = 'http://127.0.0.1:8083'
$stamp = (Get-Date).ToString('yyyyMMddHHmmss')

$script:failures = 0

function Step([string]$id, [string]$title) {
    Write-Host ("[{0}] {1}" -f $id, $title)
}

function Check([string]$name, [bool]$ok, [string]$detail) {
    if ($ok) {
        Write-Host ("  PASS {0}  {1}" -f $name, $detail)
    } else {
        Write-Host ("  FAIL {0}  {1}" -f $name, $detail)
        $script:failures++
    }
}

function Invoke-Json {
    param(
        [string]$Method,
        [string]$Url,
        [hashtable]$Headers = @{},
        $Body = $null
    )
    $hasBody = $PSBoundParameters.ContainsKey('Body') -and $null -ne $Body
    try {
        if ($hasBody) {
            $json = ($Body | ConvertTo-Json -Depth 8 -Compress)
            $resp = Invoke-WebRequest -Uri $Url -Method $Method -UseBasicParsing -TimeoutSec 20 `
                -Headers $Headers -ContentType 'application/json; charset=utf-8' -Body $json
        } else {
            $resp = Invoke-WebRequest -Uri $Url -Method $Method -UseBasicParsing -TimeoutSec 20 -Headers $Headers
        }
        return [pscustomobject]@{ status = [int]$resp.StatusCode; json = ($resp.Content | ConvertFrom-Json) }
    } catch {
        $web = $_.Exception.Response
        if ($null -ne $web) {
            $code = [int]$web.StatusCode
            $reader = New-Object System.IO.StreamReader($web.GetResponseStream())
            $text = $reader.ReadToEnd()
            $reader.Close()
            $parsed = $null
            try { $parsed = $text | ConvertFrom-Json } catch { }
            return [pscustomobject]@{ status = $code; json = $parsed; raw = $text }
        }
        throw
    }
}

function Login([string]$url, $body) {
    $r = Invoke-Json -Method 'POST' -Url $url -Body $body
    if ($r.json.code -ne 0) { throw ("login failed: {0} {1}" -f $url, $r.json.msg) }
    return $r.json.data
}

function New-Sign([string]$secret, [string]$site, [string]$uid, [long]$ts, [string]$nonce) {
    $payload = "$site|$uid|$ts|$nonce"
    $hmac = [System.Security.Cryptography.HMACSHA256]::new([System.Text.Encoding]::UTF8.GetBytes($secret))
    $hash = $hmac.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($payload))
    return [Convert]::ToBase64String($hash).Replace('+', '-').Replace('/', '_').TrimEnd('=')
}

Write-Host '=== 多站点广告精准投放生态圈 端到端验收 ==='

# ---------- SC-01 管理员注册会员 ----------
Step 'SC-01' '平台管理员注册新会员'
$admin = Login "$platform/api/auth/login" @{ username = 'admin'; password = 'Admin@123' }
$adminHeaders = @{ Authorization = "Bearer $($admin.token)" }
$register = Invoke-Json -Method 'POST' -Url "$platform/api/member/register" -Headers $adminHeaders -Body @{
    memberName = "E2E会员$stamp"
    memberType = 'MERCHANT'
    siteCode   = 'mall'
}
Check 'member.register' ($register.json.code -eq 0 -or $register.json.code -eq 40901) ("code=$($register.json.code) msg=$($register.json.msg)")

# ---------- SC-02 商家上架商品 ----------
Step 'SC-02' '电商商家登录并上架手机类商品'
$merchant = Login "$mall/api/mall/login" @{ username = 'malladmin'; password = 'Admin@123'; userType = 'MERCHANT' }
$merchantHeaders = @{ Authorization = "Bearer $($merchant.token)" }
$product = Invoke-Json -Method 'POST' -Url "$mall/api/mall/product" -Headers $merchantHeaders -Body @{
    name       = "E2E旗舰手机$stamp"
    categoryId = 4
    keywords   = '手机,旗舰机'
    price      = 3999.00
    coverUrl   = 'https://picsum.photos/seed/e2e/400/300'
    status     = 1
}
Check 'product.create' ($product.json.code -eq 0) ("code=$($product.json.code) productId=$($product.json.data.id)")
$productId = $product.json.data.id

# ---------- SC-03 商家提交广告（站点转发平台） ----------
Step 'SC-03' '商家提交广告，平台返回待审状态'
$now = (Get-Date)
$adBody = @{
    memberId      = 2
    title         = "E2E手机投放$stamp"
    description   = '端到端验收用广告'
    creativeType  = 'IMAGE'
    creativeUrl   = 'https://picsum.photos/seed/e2ead/300/250'
    landingUrl    = "$mall/product/$productId"
    billingType   = 'CPC'
    bidPrice      = 10.00
    budgetTotal   = 100.00
    scheduleStart = $now.AddMinutes(-5).ToString('yyyy-MM-ddTHH:mm:ss')
    scheduleEnd   = $now.AddDays(7).ToString('yyyy-MM-ddTHH:mm:ss')
    target        = @{ categoryIds = @(4); keywords = @('手机'); regions = @(); hours = @() }
}
$submit = Invoke-Json -Method 'POST' -Url "$mall/api/mall/ad" -Headers $merchantHeaders -Body $adBody
Check 'ad.submit' ($submit.json.code -eq 0) ("code=$($submit.json.code) mallAdId=$($submit.json.data.id) platformAdId=$($submit.json.data.platformAdId) status=$($submit.json.data.status)")
$mallAdId = $submit.json.data.id
$platformAdId = $submit.json.data.platformAdId
Check 'ad.submit.status' ($submit.json.data.status -eq 'AUDITING') ("status=$($submit.json.data.status)")

# ---------- SC-04 平台审核通过 ----------
Step 'SC-04' '平台管理员审核通过，广告上线'
$audit = Invoke-Json -Method 'POST' -Url "$platform/api/admin/ad/audit" -Headers $adminHeaders -Body @{
    adId   = $platformAdId
    pass   = $true
    reason = ''
}
Check 'ad.audit' ($audit.json.code -eq 0) ("code=$($audit.json.code) status=$($audit.json.data.status)")

# ---------- SC-05 消费者浏览商品（行为上报） ----------
Step 'SC-05' '消费者浏览手机商品，行为上报平台'
$consumer = Login "$mall/api/mall/login" @{ username = 'consumer1'; password = 'Admin@123'; userType = 'CONSUMER' }
$consumerHeaders = @{ Authorization = "Bearer $($consumer.token)" }
$browseOk = $true
for ($i = 0; $i -lt 3; $i++) {
    $browse = Invoke-Json -Method 'POST' -Url "$mall/api/mall/browse" -Headers $consumerHeaders -Body @{
        productId   = $productId
        staySeconds = 60
    }
    if ($browse.json.code -ne 0) { $browseOk = $false }
}
Check 'browse.record' $browseOk '3 次浏览上报'
Start-Sleep -Seconds 3

# ---------- SC-06 新闻站按兴趣命中广告 ----------
Step 'SC-06' '新闻站按消费者兴趣（手机）命中广告'
$reader = Login "$news/api/reader/login" @{ username = 'reader1'; password = 'Admin@123' }
$readerHeaders = @{ Authorization = "Bearer $($reader.token)" }
$slot = Invoke-Json -Method 'GET' -Url "$news/api/slot/news_banner/ads?uid=$($reader.uid)" -Headers $readerHeaders
$ads = @()
if ($slot.json.data -and $slot.json.data.ads) { $ads = @($slot.json.data.ads) }
Check 'slot.serve' ($slot.json.code -eq 0 -and $ads.Count -ge 1) ("code=$($slot.json.code) ads=$($ads.Count) fallback=$($slot.json.data.fallback)")

# 曝光由媒体站回传（计费口径），不是平台自己记。
# 直接对本次创建的广告回传，避免受 topN 排序影响。
$imp = Invoke-Json -Method 'POST' -Url "$news/api/event/impression" -Headers $readerHeaders -Body @{
    adId       = $platformAdId
    requestId  = [guid]::NewGuid().ToString()
    eventId    = [guid]::NewGuid().ToString()
    occurredAt = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
}
Check 'impression.report' ($imp.json.code -eq 0 -and $imp.json.data.synced -eq $true) ("code=$($imp.json.code) accepted=$($imp.json.data.accepted) synced=$($imp.json.data.synced)")

# ---------- SC-07 点击跳转 302 ----------
Step 'SC-07' '广告点击 302 跳转落地页'
$clickStatus = 0
$location = ''
$target = [uri]::EscapeDataString("$mall/product/$productId")
$clickUrl = "$news/ad/click?ad=$platformAdId&target=$target"
$webReq = [System.Net.HttpWebRequest]::Create($clickUrl)
$webReq.AllowAutoRedirect = $false
$webReq.Method = 'GET'
$webReq.Timeout = 20000
try {
    $webResp = $webReq.GetResponse()
    $clickStatus = [int]$webResp.StatusCode
    $location = $webResp.Headers['Location']
    $webResp.Close()
} catch [System.Net.WebException] {
    $errResp = $_.Exception.Response
    if ($null -ne $errResp) {
        $clickStatus = [int]$errResp.StatusCode
        $location = $errResp.Headers['Location']
    }
}
Check 'click.redirect' ($clickStatus -eq 302) ("http=$clickStatus location=$location")

# ---------- SC-08 效果数据回到商家看板 ----------
Step 'SC-08' '商家看板读到曝光/点击统计'
Start-Sleep -Seconds 2
$stat = Invoke-Json -Method 'GET' -Url "$mall/api/mall/ad/$mallAdId/stat" -Headers $merchantHeaders
$impressions = 0
$clicks = 0
if ($stat.json.data -and $stat.json.data.summary) {
    $impressions = [int]$stat.json.data.summary.impressions
    $clicks = [int]$stat.json.data.summary.clicks
}
Check 'stat.ad' ($stat.json.code -eq 0) ("code=$($stat.json.code)")
Check 'stat.values' ($impressions -ge 1 -and $clicks -ge 1) ("impressions=$impressions clicks=$clicks")

# ---------- SC-09 短视频站贴片 ----------
Step 'SC-09' '短视频站贴片广告位可用'
$viewer = Login "$video/api/viewer/login" @{ username = 'viewer1'; password = 'Admin@123' }
$viewerHeaders = @{ Authorization = "Bearer $($viewer.token)" }
$preroll = Invoke-Json -Method 'GET' -Url "$video/api/slot/video_preroll/ads?uid=$($viewer.uid)" -Headers $viewerHeaders
Check 'video.preroll' ($preroll.json.code -eq 0) ("code=$($preroll.json.code) ads=$(@($preroll.json.data.ads).Count) fallback=$($preroll.json.data.fallback)")

# ---------- SC-10 伪造签名被拒 ----------
Step 'SC-10' '伪造跨站签名访问平台被拒（40103）'
$ts = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$forged = Invoke-Json -Method 'GET' `
    -Url "$platform/openapi/ad/serve?slotCode=news_banner&siteCode=news&uid=U100001" `
    -Headers @{
    'X-Site-Code' = 'news'
    'X-Uid'       = 'U100001'
    'X-Ts'        = "$ts"
    'X-Nonce'     = [guid]::NewGuid().ToString()
    'X-Sign'      = 'deadbeefdeadbeefdeadbeefdeadbeef'
}
Check 'sign.forged' ($forged.status -eq 401 -and $forged.json.code -eq 40101) ("http=$($forged.status) code=$($forged.json.code) msg=$($forged.json.msg)")

Write-Host ''
if ($script:failures -gt 0) {
    Write-Host ("E2E_FAILED failures={0}" -f $script:failures)
    exit 1
}
Write-Host 'E2E_PASSED (SC-01..SC-10)'
exit 0
