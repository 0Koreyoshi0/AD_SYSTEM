# 汇总一次云端升级需要填进「提示词模板」的参数：jar 指纹、前端产物、迁移脚本。
# 前提：先 scripts\mvn21.cmd -B -DskipTests package，并把四个 jar 复制到 dist-backend\。
# 用法：scripts\deploy-prepare.cmd   （输出直接贴进 docs\部署手册.md 附录 E.3）
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

function Line([string]$text) { Write-Host $text }

Line '=== 本期填写块（贴进 docs\部署手册.md 附录 E.3）==='
Line ''
Line ("生成时间： " + (Get-Date).ToString('yyyy-MM-dd HH:mm'))
Line '版本：     手工填：升级前 -> 升级后'
Line ''

# ---------- 1. jar 指纹 ----------
Line '## jar 指纹（sha256，与服务器 sha256sum 逐字比对）'
Line ''
$dist = Join-Path $root 'dist-backend'
$jars = @()
if (Test-Path $dist) {
    $jars = @(Get-ChildItem (Join-Path $dist '*.jar') -ErrorAction SilentlyContinue | Sort-Object Name)
}
if ($jars.Count -eq 0) {
    Line '  缺少 dist-backend\*.jar —— 先打包并复制：'
    Line '    .\scripts\mvn21.cmd -B -DskipTests package'
    Line '    New-Item -ItemType Directory -Force dist-backend | Out-Null'
    Line '    Copy-Item ad-platform\target\ad-platform-1.0.0.jar,ad-mall\target\ad-mall-1.0.0.jar,ad-media-news\target\ad-media-news-1.0.0.jar,ad-media-video\target\ad-media-video-1.0.0.jar dist-backend\'
} else {
    foreach ($jar in $jars) {
        $hash = (Get-FileHash $jar.FullName -Algorithm SHA256).Hash.ToLower()
        Line ("  {0}  {1}  ({2:N1} MB)" -f $hash, $jar.Name, ($jar.Length / 1MB))
    }
}
Line ''

# ---------- 2. 前端产物 ----------
Line '## 前端产物（只替换改动过的站点；拿不准就全换，纯静态无副作用）'
Line ''
foreach ($app in @('mall-web', 'platform-web', 'news-web', 'video-web')) {
    $index = Join-Path $root ("web\$app\dist\index.html")
    if (Test-Path $index) {
        $item = Get-Item $index
        Line ("  {0,-14} dist 就绪，index.html 构建于 {1}" -f $app, $item.LastWriteTime.ToString('yyyy-MM-dd HH:mm'))
    } else {
        Line ("  {0,-14} 无 dist（未构建或未改动）" -f $app)
    }
}
Line ''

# ---------- 3. 迁移脚本 ----------
Line '## 迁移脚本（按顺序；全新安装用的 00~04 不要在生产执行）'
Line ''
$sqlDir = Join-Path $root 'deploy\sql'
foreach ($sql in @(Get-ChildItem (Join-Path $sqlDir '0*.sql') -ErrorAction SilentlyContinue | Where-Object { $_.Name -match '^\d{2}-v' } | Sort-Object Name)) {
    Line ("  {0}   （待上传到 /tmp 后执行）" -f $sql.Name)
}
$hasSeed = Test-Path (Join-Path $sqlDir '90-seed.sql')
if ($hasSeed) {
    Line '  90-seed.sql   （已在 /opt/adput/sql，新账号/种子回填靠它）'
}
Line '  说明：迁移脚本必须幂等（重复执行不报错）；脚本自身带 USE <db>;，否则会 ERROR 1046。'
Line ''

# ---------- 4. 打包用的 tar ----------
Line '## 待上传产物（本地打好包后 scp 到 /tmp）'
Line ''
foreach ($name in @('adput-backend.tar.gz', 'adput-web-mall.tar.gz', 'adput-web-platform.tar.gz', 'adput-web-news.tar.gz', 'adput-web-video.tar.gz')) {
    $path = Join-Path $root $name
    if (Test-Path $path) {
        $item = Get-Item $path
        Line ("  {0,-26} {1:N2} MB" -f $name, ($item.Length / 1MB))
    }
}
Line '  未列出的包 = 本次不需要上传。'
Line ''
Line '=== 填写块结束：把「版本」与「迁移脚本」两处补成本期实际值即可 ==='
