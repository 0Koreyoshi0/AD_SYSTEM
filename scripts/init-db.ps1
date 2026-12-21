# Initialize the four databases from deploy/sql (idempotent; safe to run twice).
# Reads credentials from <repo>/.env (git-ignored) and hands them to mysql through a
# temporary --defaults-extra-file, so the password never appears on the command line.
# ASCII-only on purpose: Windows PowerShell 5.1 reads BOM-less scripts as ANSI.
$ErrorActionPreference = 'Continue'

$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) {
    Write-Host 'FAIL: .env not found. Copy .env.example to .env and fill DB_PASSWORD.'
    exit 1
}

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

$iniLines = @(
    '[client]',
    "host=$dbHost",
    "port=$dbPort",
    "user=$dbUser",
    "password=$dbPass",
    'default-character-set=utf8mb4'
)
Set-Content -LiteralPath $ini -Value $iniLines -Encoding ASCII

$files = @(
    '00-databases.sql',
    '01-ad_platform.sql',
    '02-ad_mall.sql',
    '03-ad_news.sql',
    '04-ad_video.sql',
    '05-v1.1.sql',
      '06-ad-ref-audit.sql',
      '07-ad-slot-assignment.sql',
  '08-ad-slot-assignment-uid.sql',
    '09-bind.sql',
    '10-ad-per-product.sql',
    '90-seed.sql'
)

$failed = 0
foreach ($f in $files) {
    $path = Join-Path $root ("deploy\sql\" + $f)
    if (-not (Test-Path $path)) { Write-Host "FAIL: missing deploy\sql\$f"; $failed++; continue }
    $line = '"' + $mysql + '" --defaults-extra-file="' + $ini + '" < "' + $path + '"'
    $out = cmd /c $line 2>&1
    $code = $LASTEXITCODE
    if ($out) { $out | ForEach-Object { Write-Host $_ } }
    if ($code -ne 0) { Write-Host "FAIL: $f (exit $code)"; $failed++ } else { Write-Host "OK   $f" }
}

Remove-Item -LiteralPath $ini -Force -ErrorAction SilentlyContinue

if ($failed -gt 0) { Write-Host "init-db: $failed file(s) failed."; exit 1 }
Write-Host 'init-db: all SQL files applied.'
exit 0
