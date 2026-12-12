# Start the four backend services (platform first), wait until every port accepts TCP.
# Usage:  powershell -ExecutionPolicy Bypass -File scripts\start-all.ps1 [-TimeoutSec 120]
param([int]$TimeoutSec = 120)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$java = 'C:\Program Files\Java\jdk-21\bin\java.exe'
if (-not (Test-Path $java)) {
    Write-Error "JDK21 not found: $java"
    exit 1
}

$apps = @(
    @{ name = 'platform'; dir = 'ad-platform';    jar = 'ad-platform-1.0.0.jar';    port = 8081 },
    @{ name = 'mall';     dir = 'ad-mall';        jar = 'ad-mall-1.0.0.jar';        port = 8080 },
    @{ name = 'news';     dir = 'ad-media-news';  jar = 'ad-media-news-1.0.0.jar';  port = 8082 },
    @{ name = 'video';    dir = 'ad-media-video'; jar = 'ad-media-video-1.0.0.jar'; port = 8083 }
)

foreach ($a in $apps) {
    $jarPath = Join-Path $root "$($a.dir)\target\$($a.jar)"
    if (-not (Test-Path $jarPath)) {
        Write-Error "missing jar: $jarPath  (run: scripts\mvn21.cmd -B -DskipTests package)"
        exit 1
    }
}

$logDir = Join-Path $root 'logs'
if (-not (Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir | Out-Null }

$started = @()
foreach ($a in $apps) {
    $out = Join-Path $logDir "$($a.name).out.log"
    $err = Join-Path $logDir "$($a.name).err.log"
    $p = Start-Process -FilePath $java `
        -ArgumentList @('-Xmx256m', '-jar', "target\$($a.jar)") `
        -WorkingDirectory (Join-Path $root $a.dir) `
        -RedirectStandardOutput $out -RedirectStandardError $err `
        -PassThru -WindowStyle Hidden
    $started += [pscustomobject]@{ name = $a.name; pid = $p.Id; port = $a.port }
    Write-Host ("started {0,-9} pid={1} port={2}" -f $a.name, $p.Id, $a.port)
}
$started | ConvertTo-Json | Set-Content (Join-Path $logDir 'pids.json') -Encoding UTF8

$deadline = (Get-Date).AddSeconds($TimeoutSec)
$ready = @{}
while ((Get-Date) -lt $deadline -and $ready.Count -lt $apps.Count) {
    Start-Sleep -Seconds 2
    foreach ($s in $started) {
        if ($ready.ContainsKey($s.port)) { continue }
        $client = New-Object System.Net.Sockets.TcpClient
        try {
            $client.Connect('127.0.0.1', $s.port)
            $ready[$s.port] = $true
            Write-Host ("port {0} up ({1})" -f $s.port, $s.name)
        } catch {
            # not up yet
        } finally {
            $client.Dispose()
        }
    }
}

if ($ready.Count -lt $apps.Count) {
    Write-Error ("only {0}/{1} services became ready, see logs\{2}.out.log" -f $ready.Count, $apps.Count, $apps[0].name)
    exit 1
}
Write-Host 'ALL_READY'
