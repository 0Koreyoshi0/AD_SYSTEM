# Static isolation check (NFR-07): each site has its own database and never reads another one.
#
#   1. no cross-schema SQL in Java string literals (FROM/JOIN/INTO/UPDATE ad_xxx.)
#   2. exactly one spring.datasource.url per application
#   3. media apps never import platform classes
#   4. deploy/sql/<app> scripts only touch their own schema
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$failed = $false
$schemas = @('ad_platform', 'ad_mall', 'ad_news', 'ad_video')

# --- 1. cross-schema SQL in Java sources -------------------------------------
$sqlPattern = '(?i)\b(?:from|join|into|update)\s+(?:ad_platform|ad_mall|ad_news|ad_video)\s*\.'
$javaFiles = Get-ChildItem -Path $root -Recurse -Filter '*.java' -File |
    Where-Object { $_.FullName -notmatch '\\target\\' }
$crossRefs = @()
foreach ($f in $javaFiles) {
    $hits = Select-String -LiteralPath $f.FullName -Pattern $sqlPattern -AllMatches -Encoding UTF8
    foreach ($h in $hits) {
        $crossRefs += ("{0}:{1}  {2}" -f $f.FullName.Replace($root + '\', ''), $h.LineNumber, $h.Line.Trim())
    }
}
if ($crossRefs.Count -gt 0) {
    Write-Host 'FAIL cross-schema SQL found in java sources:'
    $crossRefs | ForEach-Object { Write-Host ("  " + $_) }
    $failed = $true
} else {
    Write-Host 'PASS cross-schema-sql-in-java=0'
}

# --- 2. one datasource per app ----------------------------------------------
foreach ($app in @('ad-platform', 'ad-mall', 'ad-media-news', 'ad-media-video')) {
    $ymlFiles = Get-ChildItem -Path (Join-Path $root $app) -Recurse -Include 'application*.yml', 'application*.yaml', 'application*.properties' -File |
        Where-Object { $_.FullName -notmatch '\\target\\' }
    $urlCount = 0
    foreach ($y in $ymlFiles) {
        $text = Get-Content $y.FullName -Raw
        $urlCount += ([regex]::Matches($text, 'jdbc:mysql')).Count
    }
    if ($urlCount -eq 1) {
        Write-Host ("PASS {0} datasource-url-count=1" -f $app)
    } else {
        Write-Host ("FAIL {0} datasource-url-count={1}" -f $app, $urlCount)
        $failed = $true
    }
}

# --- 3. media apps must not depend on platform classes ----------------------
foreach ($app in @('ad-media-news', 'ad-media-video')) {
    $hits = Get-ChildItem -Path (Join-Path $root $app) -Recurse -Filter '*.java' -File |
        Where-Object { $_.FullName -notmatch '\\target\\' } |
        Select-String -Pattern 'com\.adput\.platform' -List
    if ($hits) {
        Write-Host ("FAIL {0} imports platform classes" -f $app)
        $hits | ForEach-Object { Write-Host ("  " + $_.Path) }
        $failed = $true
    } else {
        Write-Host ("PASS {0} media-imports-platform=0" -f $app)
    }
}

# --- 4. schema scripts stay inside their own database ----------------------
$scriptMap = @(
    @{ file = '01-ad_platform.sql'; schema = 'ad_platform' },
    @{ file = '02-ad_mall.sql';     schema = 'ad_mall' },
    @{ file = '03-ad_news.sql';     schema = 'ad_news' },
    @{ file = '04-ad_video.sql';    schema = 'ad_video' },
    @{ file = '05-v1.1.sql';        schema = 'ad_platform' },
    @{ file = '06-ad-ref-audit.sql'; schema = 'ad_mall' },
    @{ file = '07-ad-slot-assignment.sql'; schema = 'ad_platform' },
    @{ file = '08-ad-slot-assignment-uid.sql'; schema = 'ad_platform' }
)
foreach ($m in $scriptMap) {
    $path = Join-Path $root ("deploy\sql\" + $m.file)
    if (-not (Test-Path $path)) {
        Write-Host ("FAIL missing schema script {0}" -f $m.file)
        $failed = $true
        continue
    }
    $text = Get-Content $path -Raw
    $foreign = @()
    foreach ($s in $schemas) {
        if ($s -eq $m.schema) { continue }
        if ($text -match ('\b' + $s + '\s*\.')) { $foreign += $s }
    }
    if ($foreign.Count -gt 0) {
        Write-Host ("FAIL {0} references foreign schema(s): {1}" -f $m.file, ($foreign -join ', '))
        $failed = $true
    } else {
        Write-Host ("PASS {0} touches-only={1}" -f $m.file, $m.schema)
    }
}

if ($failed) {
    Write-Host 'ISOLATION_CHECK_FAILED'
    exit 1
}
Write-Host 'ISOLATION_CHECK_PASSED'
