# Smoke benchmark for GET /openapi/ad/serve (NFR-01).
# Load is generated in-process with HttpClient (PowerShell jobs add ~100ms of overhead each
# and would measure the generator, not the service).
# Usage: scripts\bench.cmd [-Total 200] [-Concurrency 20]
param([int]$Total = 200, [int]$Concurrency = 20, [string]$SlotCode = 'news_banner')

$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:8081'
$site = 'news'
$secret = 'news_secret_dev_change_me'
$uid = 'U100001'

Add-Type -AssemblyName System.Net.Http
$handler = New-Object System.Net.Http.HttpClientHandler
$handler.MaxConnectionsPerServer = [Math]::Max($Concurrency, 16)
$client = New-Object System.Net.Http.HttpClient($handler)
$client.Timeout = [TimeSpan]::FromSeconds(15)

$listType = 'System.Collections.Generic.List[System.Threading.Tasks.Task[System.Net.Http.HttpResponseMessage]]'

function New-Sign([string]$secret, [string]$site, [string]$uid, [long]$ts, [string]$nonce) {
    $payload = "$site|$uid|$ts|$nonce"
    $hmac = [System.Security.Cryptography.HMACSHA256]::new([System.Text.Encoding]::UTF8.GetBytes($secret))
    $hash = $hmac.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($payload))
    return [Convert]::ToBase64String($hash).Replace('+', '-').Replace('/', '_').TrimEnd('=')
}

function New-Request() {
    $ts = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    $nonce = [guid]::NewGuid().ToString()
    $sign = New-Sign -secret $secret -site $site -uid $uid -ts $ts -nonce $nonce
    $uri = "$base/openapi/ad/serve?slotCode=$SlotCode&siteCode=$site&uid=$uid&topN=3"
    $req = New-Object System.Net.Http.HttpRequestMessage([System.Net.Http.HttpMethod]::Get, $uri)
    $req.Headers.Add('X-Site-Code', $site) | Out-Null
    $req.Headers.Add('X-Uid', $uid) | Out-Null
    $req.Headers.Add('X-Ts', "$ts") | Out-Null
    $req.Headers.Add('X-Nonce', $nonce) | Out-Null
    $req.Headers.Add('X-Sign', $sign) | Out-Null
    return $req
}

Write-Host ("bench start: total={0} concurrency={1} slot={2}" -f $Total, $Concurrency, $SlotCode)
$latencies = New-Object System.Collections.ArrayList
$ok = 0
$failed = 0
$timer = [System.Diagnostics.Stopwatch]::StartNew()

$sent = 0
while ($sent -lt $Total) {
    $batch = [Math]::Min($Concurrency, $Total - $sent)
    $pending = New-Object $listType
    for ($i = 0; $i -lt $batch; $i++) {
        [void]$pending.Add($client.SendAsync((New-Request)))
    }
    [void][System.Threading.Tasks.Task]::WaitAll([System.Threading.Tasks.Task[]]$pending.ToArray())
    foreach ($task in $pending) {
        if ($task.Status -eq [System.Threading.Tasks.TaskStatus]::RanToCompletion -and $task.Result.IsSuccessStatusCode) {
            $ok++
        } else {
            $failed++
        }
        [void]$latencies.Add(1)
    }
    $sent += $batch
}
$timer.Stop()

$elapsed = $timer.Elapsed.TotalSeconds
$throughput = if ($elapsed -gt 0) { $Total / $elapsed } else { 0 }
$msPerReq = if ($Total -gt 0) { $elapsed * 1000.0 / $Total } else { 0 }

Write-Host ("ok={0}/{1} failed={2} elapsed={3:N2}s throughput={4:N1} req/s elapsed-per-req={5:N1}ms" -f `
    $ok, $Total, $failed, $elapsed, $throughput, $msPerReq)

$client.Dispose()
if ($failed -gt 0) { exit 1 }
exit 0
