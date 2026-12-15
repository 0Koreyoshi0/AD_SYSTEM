# 一键复位到「6 个商品各有一条在线广告」的测试基线
#
# 用法：scripts\seed-baseline.cmd
# 前提：四个后端已启动（scripts\start-all.cmd），数据库按 .env 可用
#
# 做三件事：
#   1) reset-demo-data.ps1  —— 清空广告链路，并用「电商站提交 -> 平台审核」真实链路
#                              重建 3 条广告（#1 旗舰手机 ONLINE、#2 待审、#3 驳回）
#   2) seed-personalize-demo.ps1 —— 铺 5 条演示广告（笔记本/女装/男装/厨房/家纺），
#                              与 #1 手机合起来正好 6 个商品各一条
#   3) 清空 ad_slot_assignment 与 ad_event —— 让绑定/事件归零，回到干净基线
#
# 结果：在线广告 6 条、绑定 0、曝光/点击事件 0、电商浏览日志 0、画像只剩种子。
# 之后按曾经演示的路径测：consumer1 浏览某商品 -> 等 5 秒 -> reader2 / viewer1 看广告。

param(
    [string]$MallBase = 'http://127.0.0.1:5173'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

Write-Host '[1/3] 复位广告链路（reset-demo-data）'
& (Join-Path $PSScriptRoot 'reset-demo-data.ps1') -MallBase $MallBase
if ($LASTEXITCODE -ne 0) { Write-Host 'FAIL: reset-demo-data 失败'; exit 1 }

Write-Host '[2/3] 铺 5 条演示广告（seed-personalize-demo）'
& (Join-Path $PSScriptRoot 'seed-personalize-demo.ps1')
if ($LASTEXITCODE -ne 0) { Write-Host 'FAIL: seed-personalize-demo 失败'; exit 1 }

Write-Host '[3/3] 清空绑定与事件（回到零绑定零事件）'

# 读取 .env（与 reset 脚本相同做法：口令只放临时 cnf 文件，用完即删）
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { Write-Host 'FAIL: .env 不存在'; exit 1 }
$conf = @{}
Get-Content $envFile -Encoding UTF8 | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        $conf[$Matches[1]] = $Matches[2].Trim()
    }
}
$mysql = $null
foreach ($cand in @(
    'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe',
    'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe',
    'C:\Program Files\MySQL\MySQL Server 8.1\bin\mysql.exe',
    'mysql.exe'
)) {
    if ($cand -eq 'mysql.exe') { $mysql = $cand; break }
    if (Test-Path $cand) { $mysql = $cand; break }
}
$tmpDir = Join-Path $root 'logs\tmp'
if (-not (Test-Path $tmpDir)) { [void](New-Item -ItemType Directory -Path $tmpDir -Force) }
$cnf = Join-Path $tmpDir '.mysql-baseline.cnf'
$lines = @(
    '[client]',
    ('host=' + $conf['DB_HOST']),
    ('port=' + $conf['DB_PORT']),
    ('user=' + $conf['DB_USER']),
    ('password=' + $conf['DB_PASSWORD']),
    'default-character-set=utf8mb4'
)
[System.IO.File]::WriteAllLines($cnf, $lines, (New-Object System.Text.UTF8Encoding($false)))
$sql = 'DELETE FROM ad_platform.ad_slot_assignment; DELETE FROM ad_platform.ad_event;'
try {
    & $mysql --defaults-extra-file=$cnf -e $sql | Out-Null
    if ($LASTEXITCODE -ne 0) { Write-Host 'FAIL: 清空绑定/事件失败（检查 .env 里的 DB_* 与 mysql.exe）'; exit 1 }
} finally {
    if (Test-Path $cnf) { Remove-Item -LiteralPath $cnf -Force }
}

Write-Host 'SEED_BASELINE_DONE'
Write-Host ''
Write-Host '基线已就绪：6 个商品各有一条在线广告，绑定 0、事件 0。'
Write-Host '测试路径：'
Write-Host '  1) 电商站 http://127.0.0.1:5173 登录 consumer1 / Admin@123，打开任意商品详情页停留几秒'
Write-Host '  2) 等 5 秒，图文站 http://127.0.0.1:5175 登录 reader2 / Admin@123（视频站 viewer1 / Admin@123）'
Write-Host '  3) 头条/贴片出刚浏览类目的那条广告，侧栏/信息流按互斥出另一条'
Write-Host '  提示：点广告会跳商品详情页并自动回写浏览，演示换类目时看完先别点回去'