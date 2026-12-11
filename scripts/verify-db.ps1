# Assert seed data counts. Exit 1 on any mismatch.
# Credentials are passed to mysql via a temporary --defaults-extra-file.
# ASCII-only on purpose (PowerShell 5.1 reads BOM-less scripts as ANSI).
$ErrorActionPreference = 'Continue'

$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { Write-Host 'FAIL: .env not found.'; exit 1 }

$cfg = @{}
Get-Content $envFile -Encoding UTF8 | ForEach-Object {
    $line = $_.Trim()
    if ($line -and -not $line.StartsWith('#') -and $line.Contains('=')) {
        $i = $line.IndexOf('=')
        $cfg[$line.Substring(0, $i).Trim()] = $line.Substring($i + 1).Trim()
    }
}

$dbHost = if ($cfg['DB_HOST']) { $cfg['DB_HOST'] } else { '127.0.0.1' }
$dbPort = if ($cfg['DB_PORT']) { $cfg['DB_PORT'] } else { '3306' }
$dbUser = if ($cfg['DB_USER']) { $cfg['DB_USER'] } else { 'root' }
$dbPass = $cfg['DB_PASSWORD']

$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
if (-not (Test-Path $mysql)) {
    $found = Get-Command mysql -ErrorAction SilentlyContinue
    if ($found) { $mysql = $found.Source } else { Write-Host 'FAIL: mysql client not found'; exit 1 }
}

$logDir = Join-Path $root 'logs'
if (-not (Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir -Force | Out-Null }
$ini = Join-Path $logDir '.mysql-client.cnf'
Set-Content -LiteralPath $ini -Encoding ASCII -Value @(
    '[client]',
    "host=$dbHost",
    "port=$dbPort",
    "user=$dbUser",
    "password=$dbPass",
    'default-character-set=utf8mb4'
)

function Invoke-Scalar([string]$sql) {
    $rows = & $mysql "--defaults-extra-file=$ini" '-N' '-B' '-e' $sql 2>&1
    if ($LASTEXITCODE -ne 0) { throw "query failed: $sql => $rows" }
    $first = $rows | Select-Object -First 1
    if ($null -eq $first) { throw "empty result: $sql" }
    return $first.ToString().Trim()
}

$checks = @(
    @{ label = 'ad_platform.member';          sql = 'SELECT COUNT(*) FROM ad_platform.member';                      op = 'eq'; expect = 4 },
    @{ label = 'ad_platform.sys_user(ADMIN)'; sql = "SELECT COUNT(*) FROM ad_platform.sys_user WHERE role='ADMIN'"; op = 'eq'; expect = 1 },
    @{ label = 'ad_platform.ad_slot';         sql = 'SELECT COUNT(*) FROM ad_platform.ad_slot';                     op = 'eq'; expect = 4 },
    @{ label = 'ad_mall.category';            sql = 'SELECT COUNT(*) FROM ad_mall.category';                        op = 'ge'; expect = 9 },
    @{ label = 'ad_mall.product';             sql = 'SELECT COUNT(*) FROM ad_mall.product';                         op = 'ge'; expect = 6 },
    @{ label = 'ad_news.news_article';        sql = 'SELECT COUNT(*) FROM ad_news.news_article';                    op = 'ge'; expect = 12 },
    @{ label = 'ad_video.video';              sql = 'SELECT COUNT(*) FROM ad_video.video';                          op = 'ge'; expect = 10 }
)

$failed = 0
foreach ($c in $checks) {
    try {
        $value = [int](Invoke-Scalar $c.sql)
    } catch {
        Write-Host ("FAIL {0,-32} query error: {1}" -f $c.label, $_.Exception.Message)
        $failed++
        continue
    }
    $ok = if ($c.op -eq 'eq') { $value -eq $c.expect } else { $value -ge $c.expect }
    $symbol = if ($c.op -eq 'eq') { '=' } else { '>=' }
    if ($ok) {
        Write-Host ("PASS {0,-32} = {1}  (expected {2} {3})" -f $c.label, $value, $symbol, $c.expect)
    } else {
        Write-Host ("FAIL {0,-32} = {1}  (expected {2} {3})" -f $c.label, $value, $symbol, $c.expect)
        $failed++
    }
}

Remove-Item -LiteralPath $ini -Force -ErrorAction SilentlyContinue

if ($failed -gt 0) { Write-Host "verify-db: $failed check(s) failed."; exit 1 }
Write-Host 'verify-db: all checks passed.'
exit 0
