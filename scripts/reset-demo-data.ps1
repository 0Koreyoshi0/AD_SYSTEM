# 重置本机演示数据：清空广告链路 -> 全部广告走「电商站提交 -> 平台审核」真实链路生成。
# 目的：开发库里不再出现平台内部/测试自建的广告，三条演示广告都能在两端对上。
# 用法：scripts\reset-demo-data.cmd [-KeepLogs]
[CmdletBinding()]
param([switch]$KeepLogs, [string]$MallBase = 'http://127.0.0.1:5173')

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$logDir = Join-Path $root 'logs\demo-reset'
if (-not (Test-Path $logDir)) { [void](New-Item -ItemType Directory -Path $logDir -Force) }

function Fail($msg) {
    Write-Host ("FAIL: " + $msg)
    exit 1
}

# ---------- 0. 读取 .env（与 init-db.ps1 相同做法，口令只在临时 cnf 里） ----------
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { Fail '.env 不存在，先按 .env.example 建一份' }
$conf = @{}
Get-Content $envFile -Encoding UTF8 | ForEach-Object {
    if ($_ -match '^\s*([A-Z_]+)\s*=\s*(.+?)\s*$') { $conf[$Matches[1]] = $Matches[2] }
}
$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
if (-not (Test-Path $mysql)) {
    $found = Get-Command mysql -ErrorAction SilentlyContinue
    if ($found) { $mysql = $found.Source } else { Fail 'mysql 客户端未找到' }
}
$ini = Join-Path $logDir '.mysql-client.cnf'
Set-Content -LiteralPath $ini -Value @(
    '[client]',
    ('user=' + $conf['DB_USER']),
    ('password=' + $conf['DB_PASSWORD']),
    ('host=' + $conf['DB_HOST']),
    ('port=' + $conf['DB_PORT'])
) -Encoding ASCII

# ---------- 1. 清空广告链路 + 测试残留 ----------
$resetSql = Join-Path $root 'scripts\demo-reset.sql'
if (-not (Test-Path $resetSql)) { Fail "缺少 scripts\demo-reset.sql" }
& cmd /c "`"$mysql`" --defaults-extra-file=`"$ini`" --default-character-set=utf8mb4 < `"$resetSql`""
if ($LASTEXITCODE -ne 0) { Fail '清空失败（检查 MySQL 是否在跑、.env 口令是否正确）' }
Write-Host 'OK   已清空 ad_platform / ad_mall / ad_news / ad_video 的广告链路数据'

# ---------- 2. 通过电商站提交 3 条广告（模拟商家操作，不直接写库） ----------
function Invoke-Json($url, $method, $bodyPath, $token) {
    $curlArgs = @('-s', '--max-time', '20', '-X', $method, $url,
        '-H', 'Content-Type: application/json', '-H', 'Origin: http://127.0.0.1:5173')
    if ($token) { $curlArgs += @('-H', ('Authorization: Bearer ' + $token)) }
    if ($bodyPath) { $curlArgs += @('--data-binary', ('@' + $bodyPath)) }
    & curl.exe @curlArgs
}

function Login($url, $user, $json) {
    $f = Join-Path $logDir ($user + '-login.json')
    [System.IO.File]::WriteAllText($f, $json, (New-Object System.Text.UTF8Encoding($false)))
    $raw = Invoke-Json $url 'POST' $f $null
    $tok = ($raw | ConvertFrom-Json).data.token
    if (-not $tok) { Fail ($user + ' 登录失败：' + $raw) }
    return $tok
}

$mallToken = Login 'http://127.0.0.1:8080/api/mall/login' 'malladmin' `
    '{"username":"malladmin","password":"Admin@123","userType":"MERCHANT"}'

$ads = @(
    @{ title = '旗舰手机限时直降 800'; budget = 1000; bid = 12.5; billing = 'CPM'
       creative = 'https://picsum.photos/seed/demo1/728/90'; landing = $MallBase + '/product/1'
       target = '{"categoryIds":[1,4,5],"keywords":["手机","旗舰机"]}' },
    @{ title = '夏季连衣裙 5 折'; budget = 500; bid = 1.2; billing = 'CPC'
       creative = 'https://picsum.photos/seed/demo2/300/250'; landing = $MallBase + '/product/4'
       target = '{"categoryIds":[2,7],"keywords":["连衣裙","女装"]}' },
    @{ title = '秋季新品预告'; budget = 300; bid = 6.0; billing = 'CPM'
       creative = 'https://picsum.photos/seed/demo3/640/360'; landing = $MallBase + '/product/2'
       target = '{"categoryIds":[1,5],"keywords":["笔记本"]}' }
)

$platformAdIds = @()
$i = 0
foreach ($ad in $ads) {
    $i++
    $payload = '{"title":"' + $ad.title + '","description":"演示数据（由电商站提交）",'
    $payload += '"creativeType":"IMAGE","creativeUrl":"' + $ad.creative + '",'
    $payload += '"landingUrl":"' + $ad.landing + '","billingType":"' + $ad.billing + '",'
    $payload += ('"bidPrice":' + $ad.bid + ',"budgetTotal":' + $ad.budget + ',')
    $payload += '"scheduleStart":"2026-01-01T00:00:00","scheduleEnd":"2026-12-31T23:59:59",'
    $payload += '"target":' + $ad.target + '}'
    $f = Join-Path $logDir ('submit-' + $i + '.json')
    [System.IO.File]::WriteAllText($f, $payload, (New-Object System.Text.UTF8Encoding($false)))
    $raw = Invoke-Json 'http://127.0.0.1:8080/api/mall/ad' 'POST' $f $mallToken
    $obj = $raw | ConvertFrom-Json
    if ($obj.code -ne 0) { Fail ('提交第 ' + $i + ' 条失败：' + $raw) }
    $platformAdIds += $obj.data.platformAdId
    Write-Host ('OK   电商站提交：' + $ad.title + ' -> 平台广告 ID ' + $obj.data.platformAdId)
}

# ---------- 3. 平台管理端审核：第 1 条通过、第 3 条驳回、第 2 条留在待审 ----------
$adminToken = Login 'http://127.0.0.1:8081/api/auth/login' 'admin' `
    '{"username":"admin","password":"Admin@123"}'

function Audit($adId, $pass, $reason) {
    $passStr = 'false'
    if ($pass) { $passStr = 'true' }
    $payload = '{"adId":' + $adId + ',"pass":' + $passStr + ',"reason":"' + $reason + '"}'
    $f = Join-Path $logDir ('audit-' + $adId + '.json')
    [System.IO.File]::WriteAllText($f, $payload, (New-Object System.Text.UTF8Encoding($false)))
    $raw = Invoke-Json 'http://127.0.0.1:8081/api/admin/ad/audit' 'POST' $f $adminToken
    $obj = $raw | ConvertFrom-Json
    if ($obj.code -ne 0) { Fail ('审核 ' + $adId + ' 失败：' + $raw) }
}

Audit $platformAdIds[0] $true ''
Write-Host ('OK   审核通过：' + $ads[0].title + '（' + $platformAdIds[0] + '）')
Audit $platformAdIds[2] $false '落地页与创意不符：创意为单品海报，落地页是商品列表页'
Write-Host ('OK   审核驳回：' + $ads[2].title + '（' + $platformAdIds[2] + '）')
Write-Host ('--   保持待审：' + $ads[1].title + '（' + $platformAdIds[1] + '）')

# ---------- 4. 广告主给已通过的广告配投放位（v1.1：配置不重新审核） ----------
$advToken = Login 'http://127.0.0.1:8081/api/auth/login' 'advertiser1' `
    '{"username":"advertiser1","password":"Admin@123"}'
$placeBody = '{"slotCodes":["news_banner","video_preroll"],"target":null}'
$f = Join-Path $logDir 'placement.json'
[System.IO.File]::WriteAllText($f, $placeBody, (New-Object System.Text.UTF8Encoding($false)))
$raw = Invoke-Json ('http://127.0.0.1:8081/api/advertiser/ad/' + $platformAdIds[0] + '/placement') 'PUT' $f $advToken
if (($raw | ConvertFrom-Json).code -ne 0) { Fail ('配置投放位失败：' + $raw) }
Write-Host 'OK   投放位配置：news_banner（图文站首页）+ video_preroll（视频站前贴片）'

# ---------- 4.5 让电商站拉一次平台（跨站只有拉取方向，镜像才会刷新） ----------
$raw = Invoke-Json 'http://127.0.0.1:8080/api/mall/ad' 'GET' $null $mallToken
if (($raw | ConvertFrom-Json).code -ne 0) { Fail ('电商站同步失败：' + $raw) }
Write-Host 'OK   电商站已同步平台状态（ad_ref 镜像刷新）'

# ---------- 5. 汇总（两端对照） ----------
Write-Host ''
Write-Host '=== 平台侧 ==='
& cmd /c "`"$mysql`" --defaults-extra-file=`"$ini`" --default-character-set=utf8mb4 --table -e `"SELECT id,title,status,slot_codes,reject_reason FROM ad_platform.advertiser_ad ORDER BY id`""
Write-Host '=== 电商站侧（ad_ref 镜像）==='
& cmd /c "`"$mysql`" --defaults-extra-file=`"$ini`" --default-character-set=utf8mb4 --table -e `"SELECT id,platform_ad_id,title,status FROM ad_mall.ad_ref ORDER BY id`""

if (-not $KeepLogs) { Remove-Item -LiteralPath $ini -Force -ErrorAction SilentlyContinue }
Write-Host ''
Write-Host 'RESET_DEMO_DATA_DONE'
Write-Host '演示账号（口令均为 Admin@123）：admin / advertiser1 / publisher1 / publisher2 / malladmin'
