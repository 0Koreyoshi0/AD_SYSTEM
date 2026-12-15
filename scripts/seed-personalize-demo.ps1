# 演示数据：给 6 个商品各铺一条对应的在线广告（每个类目一条）
#
# 用法：scripts\seed-personalize-demo.cmd
# 前提：四个后端已启动（scripts\start-all.cmd），并已跑过 scripts\reset-demo-data.cmd
#       （#1 旗舰手机 由 reset 脚本用真实链路生成，对应商品 1 手机）
#
# 商品 -> 广告对应关系（浏览哪个商品，头条/贴片就出哪条广告）：
#   商品 1 旗舰手机 Pro 12+256G（类目 4 手机） -> #1 旗舰手机限时直降 800（reset 脚本建）
#   商品 2 轻薄笔记本 14 英寸（类目 5 笔记本） -> 演示-轻薄笔记本
#   商品 3 纯棉短袖 T 恤（类目 6 男装）       -> 演示-男装短袖
#   商品 4 夏季碎花连衣裙（类目 7 女装）       -> 演示-女装连衣裙
#   商品 5 不粘炒锅 32cm（类目 8 厨房）       -> 演示-厨房炒锅
#   商品 6 全棉四件套（类目 9 家纺）           -> 演示-家纺四件套

param(
    [string]$Mall = 'http://127.0.0.1:8080',
    [string]$Platform = 'http://127.0.0.1:8081'
)

$ErrorActionPreference = 'Stop'

function Post-Json {
    param([string]$Url, [string]$Token, $Payload)
    $json = $Payload | ConvertTo-Json -Depth 8 -Compress
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($json)
    $headers = @{}
    if ($Token) { $headers['Authorization'] = 'Bearer ' + $Token }
    return Invoke-RestMethod -Uri $Url -Method Post -Headers $headers `
        -ContentType 'application/json; charset=utf-8' -Body $bytes -TimeoutSec 30
}

Write-Host '[1/3] 登录电商商家与平台管理员'
$mallLogin = Post-Json -Url ($Mall + '/api/mall/login') -Token $null -Payload @{
    username = 'malladmin'; password = 'Admin@123'; userType = 'MERCHANT'
}
$mallToken = $mallLogin.data.token
if (-not $mallToken) { throw '电商商家登录失败，检查 8080 是否已启动' }

$adminLogin = Post-Json -Url ($Platform + '/api/auth/login') -Token $null -Payload @{
    username = 'admin'; password = 'Admin@123'
}
$adminToken = $adminLogin.data.token
if (-not $adminToken) { throw '平台管理员登录失败，检查 8081 是否已启动' }

$specs = @(
    @{ title = '演示-轻薄笔记本'; productId = 2; categoryId = 5; keywords = @('笔记本', '办公'); bid = 11.0; seed = 'demo-laptop' },
    @{ title = '演示-女装连衣裙'; productId = 4; categoryId = 7; keywords = @('女装', '连衣裙'); bid = 9.5; seed = 'demo-dress' },
    @{ title = '演示-男装短袖'; productId = 3; categoryId = 6; keywords = @('男装', '短袖'); bid = 7.5; seed = 'demo-tshirt' },
    @{ title = '演示-厨房炒锅'; productId = 5; categoryId = 8; keywords = @('炒锅', '厨房'); bid = 8.0; seed = 'demo-wok' },
    @{ title = '演示-家纺四件套'; productId = 6; categoryId = 9; keywords = @('四件套', '家纺'); bid = 9.0; seed = 'demo-bedding' }
)

Write-Host '[2/3] 创建广告并送审'
$rows = @()
foreach ($s in $specs) {
    $body = @{
        productId    = $s.productId
        title        = $s.title
        creativeType = 'IMAGE'
        creativeUrl  = 'https://picsum.photos/seed/' + $s.seed + '/300/250'
        landingUrl   = 'http://127.0.0.1:5173/product/' + $s.productId
        billingType  = 'CPM'
        bidPrice     = $s.bid
        budgetTotal  = 300
        scheduleStart = '2026-01-01T00:00:00'
        scheduleEnd   = '2027-12-31T23:59:59'
        target = @{
            categoryIds = @($s.categoryId)
            keywords    = $s.keywords
            regions     = @()
            hours       = @()
        }
    }
    $created = Post-Json -Url ($Mall + '/api/mall/ad') -Token $mallToken -Payload $body
    if ($created.code -ne 0) { throw ('创建广告失败：' + $created.msg) }
    $adId = $created.data.platformAdId

    $audit = Post-Json -Url ($Platform + '/api/admin/ad/audit') -Token $adminToken -Payload @{
        adId = $adId; pass = $true; reason = ''
    }
    if ($audit.code -ne 0) { throw ('审核失败：' + $audit.msg) }
    $rows += [pscustomobject]@{ 广告ID = $adId; 标题 = $s.title; 商品 = $s.productId; 类目 = $s.categoryId; 出价 = $s.bid }
    Write-Host ('  已上架 #' + $adId + ' ' + $s.title + '（商品 ' + $s.productId + ' / 类目 ' + $s.categoryId + '）')
}

Write-Host '[3/3] 演示数据就绪（加上 reset 建的第 1 条，6 个商品各有一条对应广告）'
$rows | Format-Table -AutoSize | Out-String | Write-Host

Write-Host '浏览器演示路径：'
Write-Host '  1) 电商站 http://127.0.0.1:5173 登录 consumer1 / Admin@123'
Write-Host '  2) 打开任意一个商品详情页（1~6），停留几秒（一次浏览就够）'
Write-Host '  3) 图文站 http://127.0.0.1:5175 登录 reader2 / Admin@123，刷新首页'
Write-Host '  4) 头条与贴片应出刚浏览商品类目的那条；侧栏/信息流出另一条（同站互斥，取自长期兴趣或兜底）'
Write-Host '  提示：媒体站缓存 5 秒，刷新太快可能还是旧广告；F12 看 /api/slot/*/ads 的 adId 与 fallback'