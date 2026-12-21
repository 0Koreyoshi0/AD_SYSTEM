# 把本机数据库恢复到「基线状态」：保留平台账号、商家、10 个商品、10 条广告；
# 清空所有终端用户账号（消费者 / 读者 / 观众）与其画像、兴趣、行为、绑定、占位。
# 用法： scripts\reset-baseline.cmd
[CmdletBinding()]
param([switch]$KeepLogs)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$logDir = Join-Path $root 'logs\reset-baseline'
if (-not (Test-Path $logDir)) { [void](New-Item -ItemType Directory -Path $logDir -Force) }

function Fail($msg) {
    Write-Host ("FAIL: " + $msg)
    exit 1
}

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

$sql = Join-Path $root 'scripts\baseline-reset.sql'
if (-not (Test-Path $sql)) { Fail '缺少 scripts\baseline-reset.sql' }
& cmd /c "`"$mysql`" --defaults-extra-file=`"$ini`" --default-character-set=utf8mb4 < `"$sql`""
if ($LASTEXITCODE -ne 0) { Fail '恢复基线失败（检查 MySQL 是否在跑、.env 口令是否正确）' }

Write-Host ''
Write-Host '=== 基线状态 ==='
& cmd /c "`"$mysql`" --defaults-extra-file=`"$ini`" --default-character-set=utf8mb4 --table -e `"SELECT 'consumer' AS t, COUNT(*) AS n FROM ad_mall.consumer UNION ALL SELECT 'news.reader', COUNT(*) FROM ad_news.reader UNION ALL SELECT 'video.reader', COUNT(*) FROM ad_video.reader UNION ALL SELECT 'product', COUNT(*) FROM ad_mall.product UNION ALL SELECT 'advertiser_ad', COUNT(*) FROM ad_platform.advertiser_ad UNION ALL SELECT 'user_profile', COUNT(*) FROM ad_platform.user_profile UNION ALL SELECT 'sys_user', COUNT(*) FROM ad_platform.sys_user`""

if (-not $KeepLogs) { Remove-Item -LiteralPath $ini -Force -ErrorAction SilentlyContinue }
Write-Host ''
Write-Host 'BASELINE_RESET_DONE'
Write-Host '平台账号：admin / advertiser1 / publisher1 / publisher2（口令 Admin@123）；商家：malladmin（Admin@123）'
Write-Host '终端用户账号已清空，可直接注册验证个性化链路。'
