# End-to-end acceptance (SC-01 .. SC-15) against the four running services.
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

<#
    基线库不含任何终端用户账号（演示时由人自己注册），所以验收脚本要自己准备账号：
    先登录，登录不上就注册，再登录。注册冲突（账号已被占用）视为正常。
#>
function EnsureLogin([string]$registerUrl, $registerBody, [string]$loginUrl, $loginBody) {
    $first = Invoke-Json -Method 'POST' -Url $loginUrl -Body $loginBody
    if ($first.json.code -eq 0) { return $first.json.data }
    $reg = Invoke-Json -Method 'POST' -Url $registerUrl -Body $registerBody
    if ($reg.json.code -eq 0) { return $reg.json.data }
    $second = Invoke-Json -Method 'POST' -Url $loginUrl -Body $loginBody
    if ($second.json.code -ne 0) {
        throw ("ensure account failed: register={0} {1}; login={2} {3}" -f $reg.json.code, $reg.json.msg, $second.json.code, $second.json.msg)
    }
    return $second.json.data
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
    # 出价要压过种子广告（12.5），但不能高到一次 CPC 点击就把 100 元预算打光
    bidPrice      = [double](20 + ([DateTimeOffset]::Now.ToUnixTimeSeconds() % 60))
    budgetTotal   = 100.00
    scheduleStart = $now.AddMinutes(-5).ToString('yyyy-MM-ddTHH:mm:ss')
    scheduleEnd   = $now.AddDays(7).ToString('yyyy-MM-ddTHH:mm:ss')
    target        = @{ categoryIds = @(4); keywords = @('手机', '旗舰机'); regions = @(); hours = @() }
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
$consumer = EnsureLogin "$mall/api/mall/register" `
    @{ username = 'consumer1'; password = 'Admin@123'; userType = 'CONSUMER'; nickname = 'E2E消费者' } `
    "$mall/api/mall/login" @{ username = 'consumer1'; password = 'Admin@123'; userType = 'CONSUMER' }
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
$reader = EnsureLogin "$news/api/reader/register" `
    @{ username = 'reader1'; password = 'Admin@123'; nickname = 'E2E读者' } `
    "$news/api/reader/login" @{ username = 'reader1'; password = 'Admin@123' }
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
$viewer = EnsureLogin "$video/api/viewer/register" `
    @{ username = 'viewer1'; password = 'Admin@123'; nickname = 'E2E观众' } `
    "$video/api/viewer/login" @{ username = 'viewer1'; password = 'Admin@123' }
$viewerHeaders = @{ Authorization = "Bearer $($viewer.token)" }
$preroll = Invoke-Json -Method 'GET' -Url "$video/api/slot/video_preroll/ads?uid=$($viewer.uid)" -Headers $viewerHeaders
Check 'video.preroll' ($preroll.json.code -eq 0) ("code=$($preroll.json.code) ads=$(@($preroll.json.data.ads).Count) fallback=$($preroll.json.data.fallback)")

# ---------- SC-10 伪造签名被拒 ----------
Step 'SC-10' '伪造跨站签名访问平台被拒（40103）'
$ts = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$forged = Invoke-Json -Method 'GET' `
    -Url "$platform/openapi/ad/serve?slotCode=news_banner&siteCode=news&uid=$($reader.uid)" `
    -Headers @{
    'X-Site-Code' = 'news'
    'X-Uid'       = $reader.uid
    'X-Ts'        = "$ts"
    'X-Nonce'     = [guid]::NewGuid().ToString()
    'X-Sign'      = 'deadbeefdeadbeefdeadbeefdeadbeef'
}
Check 'sign.forged' ($forged.status -eq 401 -and $forged.json.code -eq 40101) ("http=$($forged.status) code=$($forged.json.code) msg=$($forged.json.msg)")

# ---------- SC-11 广告主自助配置投放位（v1.1） ----------
Step 'SC-11' '广告主登录平台自助配置投放位置（不重审）'
$advertiser = Login "$platform/api/auth/login" @{ username = 'advertiser1'; password = 'Admin@123' }
$advertiserHeaders = @{ Authorization = "Bearer $($advertiser.token)" }
$mine = Invoke-Json -Method 'GET' -Url "$platform/api/advertiser/ad/page?size=100" -Headers $advertiserHeaders
Check 'advertiser.page' ($mine.json.code -eq 0) ("code=$($mine.json.code) total=$($mine.json.data.total)")
$placement = Invoke-Json -Method 'PUT' -Url "$platform/api/advertiser/ad/$platformAdId/placement" `
    -Headers $advertiserHeaders -Body @{ slotCodes = @('news_banner') }
Check 'placement.save' ($placement.json.code -eq 0) ("code=$($placement.json.code) msg=$($placement.json.msg)")

# ---------- SC-12 同站两个位被拒（v1.1 硬约束） ----------
Step 'SC-12' '同一站点配两个广告位被拒（40002）'
$conflict = Invoke-Json -Method 'PUT' -Url "$platform/api/advertiser/ad/$platformAdId/placement" `
    -Headers $advertiserHeaders -Body @{ slotCodes = @('news_banner', 'news_sidebar') }
Check 'placement.conflict' ($conflict.json.code -eq 40002) ("code=$($conflict.json.code) msg=$($conflict.json.msg)")

# ---------- SC-13 投放范围是硬约束 ----------
Step 'SC-13' '没配置本位的广告不出现在该位，配置后能投出去'
function Get-ServeIds([string]$slotCode) {
    $ts = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    $nonce = [guid]::NewGuid().ToString()
    $sign = New-Sign 'news_secret_dev_change_me' 'news' '' $ts $nonce
    $r = Invoke-Json -Method 'GET' `
        -Url "$platform/openapi/ad/serve?slotCode=$slotCode&siteCode=news&uid=$($reader.uid)" `
        -Headers @{
        'X-Site-Code' = 'news'; 'X-Uid' = ''; 'X-Ts' = "$ts"; 'X-Nonce' = $nonce; 'X-Sign' = $sign
    }
    $ids = @()
    if ($r.json.data -and $r.json.data.ads) { $ids = @($r.json.data.ads | ForEach-Object { [int]$_.adId }) }
    return [pscustomobject]@{ ids = $ids; fallback = $r.json.data.fallback; code = $r.json.code }
}
$onlyVideo = Invoke-Json -Method 'PUT' -Url "$platform/api/advertiser/ad/$platformAdId/placement" `
    -Headers $advertiserHeaders -Body @{ slotCodes = @('video_preroll') }
$newsServe = Get-ServeIds 'news_banner'
Check 'placement.scope' ($onlyVideo.json.code -eq 0 -and -not ($newsServe.ids -contains $platformAdId)) `
    ("placeCode=$($onlyVideo.json.code) news_banner_ids=$($newsServe.ids -join ',') fallback=$($newsServe.fallback)")
$backNews = Invoke-Json -Method 'PUT' -Url "$platform/api/advertiser/ad/$platformAdId/placement" `
    -Headers $advertiserHeaders -Body @{ slotCodes = @('news_banner') }
$newsServe2 = Get-ServeIds 'news_banner'
Check 'placement.back' ($backNews.json.code -eq 0 -and ($newsServe2.ids -contains $platformAdId)) `
    ("placeCode=$($backNews.json.code) news_banner_ids=$($newsServe2.ids -join ',') fallback=$($newsServe2.fallback)")
# 广告主自己下线后，该位立即不再返回它（也顺手把本轮产物收干净）
$offline = Invoke-Json -Method 'POST' -Url "$platform/api/advertiser/ad/offline" `
    -Headers $advertiserHeaders -Body @{ adId = $platformAdId }
$newsServe3 = Get-ServeIds 'news_banner'
Check 'advertiser.offline' ($offline.json.code -eq 0 -and -not ($newsServe3.ids -contains $platformAdId)) `
    ("offlineCode=$($offline.json.code) news_banner_ids=$($newsServe3.ids -join ',')")

# ---------- SC-14 媒体启停广告位（v1.1） ----------
Step 'SC-14' '媒体登录平台启停自己的广告位'
$publisher = Login "$platform/api/auth/login" @{ username = 'publisher1'; password = 'Admin@123' }
$publisherHeaders = @{ Authorization = "Bearer $($publisher.token)" }
$slots = Invoke-Json -Method 'GET' -Url "$platform/api/publisher/slots" -Headers $publisherHeaders
$slotCodes = @()
if ($slots.json.data) { $slotCodes = @($slots.json.data | ForEach-Object { $_.slotCode }) }
Check 'publisher.slots' ($slots.json.code -eq 0 -and ($slotCodes -contains 'news_banner') -and -not ($slotCodes -contains 'video_preroll')) `
    ("code=$($slots.json.code) slots=$($slotCodes -join ',')")
$close = Invoke-Json -Method 'PUT' -Url "$platform/api/publisher/slots/news_sidebar/status" `
    -Headers $publisherHeaders -Body @{ status = 0 }
$afterClose = Invoke-Json -Method 'GET' -Url "$platform/api/publisher/slots" -Headers $publisherHeaders
$sidebarStatus = -1
foreach ($s in @($afterClose.json.data)) { if ($s.slotCode -eq 'news_sidebar') { $sidebarStatus = [int]$s.status } }
Check 'publisher.close' ($close.json.code -eq 0 -and $sidebarStatus -eq 0) ("closeCode=$($close.json.code) sidebarStatus=$sidebarStatus")
$reopen = Invoke-Json -Method 'PUT' -Url "$platform/api/publisher/slots/news_sidebar/status" `
    -Headers $publisherHeaders -Body @{ status = 1 }
Check 'publisher.reopen' ($reopen.json.code -eq 0) ("code=$($reopen.json.code)")

# ---------- SC-15 媒体数据与权限隔离 ----------
Step 'SC-15' '媒体看到分位数据/结算单，且不能碰广告主接口'
$pstat = Invoke-Json -Method 'GET' -Url "$platform/api/publisher/stat" -Headers $publisherHeaders
Check 'publisher.stat' ($pstat.json.code -eq 0 -and $null -ne $pstat.json.data.unfilledRate) `
    ("code=$($pstat.json.code) requests=$($pstat.json.data.requests) unfilledRate=$($pstat.json.data.unfilledRate)")
$settle = Invoke-Json -Method 'GET' -Url "$platform/api/publisher/settlement" -Headers $publisherHeaders
Check 'publisher.settlement' ($settle.json.code -eq 0) ("code=$($settle.json.code) total=$($settle.json.data.total)")
$cross = Invoke-Json -Method 'GET' -Url "$platform/api/advertiser/ad/page" -Headers $publisherHeaders
Check 'publisher.cross' ($cross.json.code -eq 40301) ("code=$($cross.json.code) msg=$($cross.json.msg)")

Write-Host ''
if ($script:failures -gt 0) {
    Write-Host ("E2E_FAILED failures={0}" -f $script:failures)
    exit 1
}
Write-Host 'E2E_PASSED (SC-01..SC-15)'
exit 0
