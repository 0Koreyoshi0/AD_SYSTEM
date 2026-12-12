# Stop the services started by start-all.ps1 (reads logs\pids.json).
$root = Split-Path -Parent $PSScriptRoot
$pidFile = Join-Path $root 'logs\pids.json'
if (-not (Test-Path $pidFile)) {
    Write-Host 'no logs\pids.json, nothing to stop'
    exit 0
}

$entries = Get-Content $pidFile -Raw | ConvertFrom-Json
foreach ($e in $entries) {
    $proc = Get-Process -Id $e.pid -ErrorAction SilentlyContinue
    if ($proc) {
        Stop-Process -Id $e.pid -Force -ErrorAction SilentlyContinue
        Write-Host ("stopped {0,-9} pid={1}" -f $e.name, $e.pid)
    } else {
        Write-Host ("already gone {0,-9} pid={1}" -f $e.name, $e.pid)
    }
}

Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
Write-Host 'DONE'
