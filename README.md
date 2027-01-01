# 多站点广告精准投放生态圈（Ad_Put_Sys）

> 软件工程课程实验 · 命题 1：由 **1 个广告平台 + 1 个电商站 + 2 个媒体站** 组成的广告生态圈。
> 四个站点各自独立部署、各自独立数据库，跨站协作**只走 HTTP 接口 + HMAC 签名**，任何一方都不能直接读对方的库。

## 一、实验要求对照

| 要求 | 本项目落地方式 |
|---|---|
| ≥ 3 类互相独立的站点 | 电商站 `ad-mall`、广告平台 `ad-platform`、媒体站 `ad-media-news` + `ad-media-video` |
| 媒体网站至少 2 个 | 新闻站（横幅/侧栏）与短视频站（信息流原生、贴片前贴）**两套独立代码**，不是同一站点改皮肤 |
| 每个站点独立数据库 | `ad_mall` / `ad_platform` / `ad_news` / `ad_video` 四库，一个应用只连自己的库 |
| 不允许直接共享网站后台数据库 | 无跨库 SQL；`ad-common` 只是**契约包**（DTO / 签名工具 / JWT 编解码 / 常量 / 异常），不含任何业务逻辑与数据访问 |
| 广告精准投放 | 行为采集 → 用户兴趣画像（7 天半衰期衰减）→ 定向召回 → 加权打分排序 → TopN 返回 + 兜底 |

## 二、体系架构

```mermaid
flowchart LR
    subgraph 电商站 ad-mall :8080
        M1[商品/类目] --- M2[浏览埋点]
        M2 --- M3[广告创建入口]
        M3 --- M4[投放效果看板]
    end
    subgraph 广告平台 ad-platform :8081
        P1[身份中心<br/>全局UID + 票据] --- P2[会员/审核]
        P2 --- P3[兴趣画像]
        P3 --- P4[召回·打分·投放]
        P4 --- P5[事件计费·预算]
        P5 --- P6[统计·日结]
    end
    subgraph 新闻站 ad-media-news :8082
        N1[文章列表/详情] --- N2[广告位渲染]
        N2 --- N3[曝光/点击上报]
    end
    subgraph 短视频站 ad-media-video :8083
        V1[视频流] --- V2[信息流原生/贴片]
        V2 --- V3[曝光/点击上报]
    end
    M2 -- 行为上报 --> P3
    M3 -- 广告提交/审核 --> P2
    M4 -- 效果查询 --> P6
    N2 -- 取广告 --> P4
    V2 -- 取广告 --> P4
    N3 -- 事件批量 --> P5
    V3 -- 事件批量 --> P5
    M1 -. 首次登录 .-> P1
```

**数据隔离**：每个应用一个 `DataSource`，只访问自己的 schema；平台持有全局用户兴趣，媒体站只拿到素材（`adId/title/imgUrl/clickUrl`），拿不到出价与得分。

## 三、模块与端口

| 模块 | 端口 | 数据库 | 职责 |
|---|---|---|---|
| `ad-platform` | 8081 | `ad_platform` | 身份中心、会员与广告审核、兴趣画像、召回打分投放、事件计费、统计日结 |
| `ad-mall` | 8080 | `ad_mall` | 商品与类目、浏览埋点与异步重试上报、广告创建入口、效果看板 |
| `ad-media-news` | 8082 | `ad_news` | 新闻内容、广告位渲染（含降级）、曝光点击上报 |
| `ad-media-video` | 8083 | `ad_video` | 视频流、原生广告与贴片（跳过 5s）、上报 |
| `ad-common` | — | — | 跨站契约：统一响应体、错误码、HMAC 签名、JWT 编解码、状态机常量、DTO、traceId 工具 |

## 四、项目结构

后端是 Maven 多模块（JDK 21 / Spring Boot 3.3），前端是 npm workspaces 的 4 个 Vue3 应用，脚本是 PowerShell（`.ps1` + `.cmd` 包装）。

```
Ad_Put_Sys/
├─ pom.xml                 父 POM（5 个模块，JDK 21）
├─ .env.example            环境变量样例（.env 不入库）
├─ ad-common/              跨站契约（43 个类，无业务、无数据访问）
│  └─ src/main/java/com/adput/common/
│     ├─ api/              统一响应 ApiResult、ErrorCode
│     ├─ constant/         站点码 SiteCode、广告状态 AdStatus、计费类型 BillingType、事件类型 EventType…
│     ├─ dto/              跨站请求/响应 DTO（26 个：投放、事件、身份、行为、兴趣…）
│     ├─ exception/        BizException + 全局异常出口约定
│     ├─ jwt/              JwtCodec（自研 HS256 编解码，不引 Spring Security 全家桶）
│     ├─ log/              TraceId / TraceIdFilter / TraceIdResponseAdvice / TraceIdInterceptor / 自动配置
│     └─ sign/             SignUtil（HMAC-SHA256 签名：siteCode|uid|ts|nonce）
├─ ad-platform/            广告平台（14 个包：广告、审核、投放、计费、画像、身份…）
│  └─ src/main/java/com/adput/platform/
│     ├─ ad/               广告与广告位、投放位置校验 PlacementService、广告位占位 AdSlotAssignmentService
│     ├─ admin/            管理端接口（会员、审核、兴趣修正）
│     ├─ advertiser/       广告主工作台（/api/advertiser/**）
│     ├─ publisher/        媒体工作台（/api/publisher/**）
│     ├─ audit/            审核流（提交 → 通过/驳回 → 重投）
│     ├─ auth/             平台账号登录、JWT、@RequireRole
│     ├─ billing/          事件接入、计费计算、预算扣减、状态机（EXHAUSTED/EXPIRED）与定时任务
│     ├─ identity/         全局 UID 签发/校验/合并、票据、HMAC 验签、nonce 防重放
│     ├─ interest/         行为 → 兴趣标签（7 天半衰期、会话衰减放大）、行为上报接口
│     ├─ match/            召回 RecallService、打分 MatchService、兜底 FallbackService、投放 AdServeService
│     ├─ report/           统计与日结（SettlementJob 00:05）
│     └─ support/          异常处理、CORS 等
├─ ad-mall/                电商站（7 个包）
│  └─ src/main/java/com/adput/mall/
│     ├─ ad/               广告创建/重投/下线入口（不存广告，只存平台引用）、效果看板
│     ├─ auth/             商家/消费者登录注册、首次登录换全局 UID、平台不可达降级
│     ├─ behavior/         浏览埋点（browse_log）+ 异步上报 + RetryJob 重试
│     ├─ config/           CORS 等项目配置
│     ├─ product/          商品与类目、公开目录、浏览埋点入口
│     ├─ stat/             商家效果数据
│     └─ support/          异常处理、traceId
├─ ad-media-news/          新闻媒体站（6 个包）
│  └─ src/main/java/com/adput/news/
│     ├─ ad/               广告位取数 SlotService（本地缓存 5s + 降级占位 AdFallback）、AdClient
│     ├─ article/          文章列表/搜索/详情
│     ├─ auth/             读者注册登录、签发自己 UID、绑定电商账号（/api/reader/bind）
│     ├─ event/            曝光/点击本地落表 event_local + 500ms 攒批上报，点击中转 /ad/click
│     └─ support/          异常处理
├─ ad-media-video/         短视频媒体站（5 个包）
│  └─ src/main/java/com/adput/video/
│     ├─ ad/               信息流原生与贴片广告（VideoSlotService，跳过 5s）
│     ├─ auth/             观众注册登录、绑定电商账号（/api/viewer/bind）
│     ├─ event/            曝光/点击上报 + /ad/click 中转
│     ├─ feed/             视频流
│     └─ support/          异常处理
├─ web/                    四个 Vue3 + Vite 前端（npm workspaces，一次 test:unit 全测）
│  ├─ mall-web/            电商站前端（5173）商品、详情、登录/注册、商家广告、看板
│  ├─ platform-web/        平台前端（5174）管理端、广告主工作台、媒体工作台（按角色渲染菜单与路由）
│  │  └─ src/views/        advertiser/ 我的广告·投放配置·我的数据；publisher/ 我的广告位·我的数据·结算单
│  ├─ news-web/            新闻站前端（5175）首页、文章、登录/注册、/bind-ad 绑定页
│  └─ video-web/           视频站前端（5176）视频流、登录/注册、/bind-ad 绑定页
├─ deploy/sql/             库与表结构（4 库）、迁移（05~10，幂等）、种子 90-seed.sql、基线数据
├─ scripts/                初始化/校验/构建/起停/e2e/隔离自检/基线重置（.cmd 为 Windows 包装）
├─ docs/                   设计与验收文档（本地留存，已 gitignore）
└─ AGENTS.md               协作约定（构建命令、踩坑清单）
```

## 五、这个生态系统怎么运转（业务逻辑）

> 一句话：**行为 → 画像 → 召回 → 打分 → 投放 → 事件 → 计费 → 统计** 是一条闭环；
> 站与站之间只通过签名 HTTP 接口握手，谁也不读谁的库。

### 1. 身份：一次登录，全网同一个人

- 每个站点自己注册、自己签发 JWT。首次登录/注册时，站点调平台 `API-01 POST /openapi/identity/issue`，用「站点 + 本地用户 id」换一个全局 UID（形如 `U100001`，同一 `(siteCode, localUserId)` 永远得到同一个 UID）。
- 平台是唯一身份中心：`user_profile` 按 UID 建档案，`user_interest` 存这个 UID 的兴趣标签。
- **媒体站先注册、后绑定**：读者/观众在新闻站、视频站注册时拿到的是**自己站点的 UID**（出随机广告）；当他在媒体站点了广告、跳到电商站登录（或注册）后，媒体站调 `/api/reader/bind`（或 `/api/viewer/bind`）把读者账号的推荐 UID 换成**电商账号的 UID**，同时后端调平台 `/openapi/identity/merge` 把读者旧 UID 的兴趣标签合并到电商 UID（同标签权重取大、活跃时间取新）。绑定后，两边的画像合在一起，个性化才算成立。
- 已绑定的媒体站账号再点广告，直接跳广告落地页，不再经过电商登录；未绑定时跳到电商登录页（带 `bindBack` 回媒体站 `/bind-ad` 完成绑定，再跳落地页）。
- 平台不可达时**降级**：站点登录仍成功（`degraded=true`，UID 为空），广告位返回占位素材，事件落本地待重试，绝不让媒体站报错。

### 2. 行为采集与兴趣画像（个性化从这里开始）

- 电商站详情页打开 → 记 `browse_log`，异步上报平台 `POST /openapi/behavior/browse`；平台不可达则失败计数、`RetryJob` 定时重试。
- 平台 `InterestService.applyBehavior`：写 `behavior_log`，然后更新 `user_interest`：
  - 类目标签 α=25、关键词 α=25，停留 >30 秒整体 ×1.5；同一标签再次命中按 `w' = w · 2^(-Δt/168h) + α`（**7 天半衰期**）计算，上限 100。
  - **会话层（最近意图）**：最近一次行为上报带出的标签被抬到峰值 100（会话有效期默认 30 分钟，`adput.platform.recent-window-minutes`）；更早的标签按 3h/12h/48h 分档 ×0.85/0.7/0.55/0.4 衰减。所以「刚看过的类目」能立刻压过权重更高但更久以前的旧兴趣。
  - 每次行为上报后，平台会**清掉该用户的广告位占位**，让下一次广告请求立刻按新兴趣重新决策。
- 兴趣可被管理员手工修正（`/openapi/interest/**`）。

### 3. 投放决策（平台的核心）

媒体站页面加载广告位 → `GET /openapi/ad/serve?slotCode=…&siteCode=…&uid=…`（HMAC 签名）。平台 `AdServeService.decide` 按三级顺序选品：

1. **定向候选**（有 UID 才走）：`RecallService` 先按「状态 + 排期 + 预算」查候选，再内存过滤投放位置 / 地域 / 时段；然后用用户画像算相关性 `match`（类目命中取最高类目权重、关键词命中取最高关键词权重 ×0.8，取大者；无定向广告固定 0.3），`match ≥ min-match(0.3)` 才参投；**会话层优先于长期层**；同一层内按 `score = 100 × (0.6·match + 0.2·bidNorm + 0.2·ctrNorm)` 排序并优先「命中标签最近看过」的。`ctrNorm = (clicks+1)/(impressions+100)` 把新广告的 CTR 拉回中性。
2. **可投池**：定向没选出时按出价/CTR 从池子里取（等价旧版兜底）；未登录请求（无 uid）不做画像，直接从池子里随机取。
3. **平台兜底创意**：池子也空时返回平台占位素材；没有配置就返回空，由媒体站渲染本地占位。

约束：**同一条广告在同一个站点最多只占一个广告位**（`ad_slot_assignment` 占位表，自动投放的广告会 upsert，手工配置了 `slot_codes` 的广告不写占位）；广告主没配投放位（`slot_codes` 为空）表示「任意站点任意位」，由平台现场分配；每个站点至多 1 个广告位；单次返回条数 = 该广告位 `capacity`（默认 1）。占位素材 `fallback=true`，**不上报、不计费**。

### 4. 事件与计费

- 媒体站曝光/点击先写本地 `event_local`（`event_id` 唯一幂等），500ms 定时攒批（每批 ≤50）调平台 `POST /openapi/ad/event/batch`；平台不可达就保留 `synced=0` 等下次重试。
- 平台事件接入：校验 → 幂等（`event_id` 唯一）→ 频率限制 → 计费（尽力而为，事件必须入库）。计费规则：`CPM` 单次曝光 = 出价/1000，`CPC` 单次点击 = 出价。
- 预算扣减是一条 SQL 同时「判断余额 + 扣减」（并发安全），同事务写 `budget_ledger`；余额扣到 0 置 `EXHAUSTED`。
- 状态机：`DRAFT → PENDING_AUDIT → ONLINE / REJECTED → OFFLINE / EXPIRED / EXHAUSTED`；排期结束由 `AdStateJob` 每分钟自动置 `EXPIRED`。
- 广告生命周期：电商站提交/重投/下线，平台审核；投到哪个位、投给谁由广告主在平台工作台配置（`slot_codes` + `target_json`），**保存即生效、不需要重审**。
- 每天 00:05 `SettlementJob` 结算前一天，生成媒体日结单；广告效果按日查询（缺失补 0）。

### 5. 典型链路：新闻站读者点广告 → 看商品详情

1. 读者在新闻站注册（签发自己的 UID）→ 首页拿到广告（平台按 UID 投放）。
2. 点广告：媒体站账号**未绑定**电商账号 → 跳到电商登录页（带 `redirect`=广告落地页、`bindBack`=新闻站 `/bind-ad`）。
3. 电商登录页 → 点「注册账号」→ 注册（电商站）→ 提示「注册成功，请登录」（**不自动登录**，参数原样带下去）→ 跳回电商登录页（账号已预填）。
4. 输入密码登录成功 → 电商站按 `bindBack` 跳回新闻站 `/bind-ad` → 调 `/api/reader/bind` 换 UID + 平台合并兴趣 → 跳到广告落地页（商品详情）。
5. 之后该读者再点广告：已绑定 → 直接跳落地页。

（新闻站读者注册后同样是「注册成功，请登录」→ 回登录页 → 登录成功再回 `redirect`，不再注册即登录。）

### 6. 降级设计（媒体站对平台是弱依赖）

- 广告位取数：平台不可达 → `fallback=true` + 本地占位素材（页面不开天窗）；缓存 5 秒。
- 事件上报：平台不可达 → 本地 `synced=0` 待重试，不影响跳转。
- 身份签发：平台不可达 → 登录成功但 `uid` 为空（`degraded=true`），之后重试补齐。
- 广告状态同步（电商站列表）：平台不可达 → 返回本地缓存并标 `stale=true`。

## 六、技术栈

JDK 21 · Spring Boot 3.3.0 · MyBatis-Plus 3.5.7 · MySQL 8.0 · JUnit 5 + MockMvc + JsonPath · BCrypt（`spring-security-crypto`）· Vue 3 + Vite + Element Plus + vue-router + axios（前端 4 应用）
Maven 使用项目内包装 `scripts/mvn21.cmd`（临时把 `JAVA_HOME` 指向 JDK 21，**不改全局环境变量**），依赖仓库放在项目内 `.m2repo/`。

### 日志与链路追踪

- 4 个服务都用 Logback 输出 **JSON 单行**日志，写到各自工作目录下的 `logs/<app>-info.log`（14 天）与 `logs/<app>-error.log`（30 天），同时输出到 stdout（systemd journald / `start-all.cmd` 重定向可看）。
- 每个请求进入时，`TraceIdFilter` 读取或生成 `X-Trace-Id` 写入 MDC 并回写响应头；响应体 `ApiResult.traceId` 同步回填（`TraceIdResponseAdvice`），前端 F12 里能直接看到。
- 站点之间调平台时（`RestClient` 出站）自动带 `X-Trace-Id`，可以按同一个号把电商/图文/视频与平台的日志串起来。
- 查日志：`grep '"traceId":"<traceId>"' logs/*.log`（Windows：`Select-String -Path logs\*.log -Pattern '"traceId":"<traceId>"'`）。

## 七、快速开始

### 演示账号（口令统一 `Admin@123`，仅本地实验环境）

| 账号 | 角色 | 归属 | 能做什么 |
|---|---|---|---|
| `admin` | `ADMIN` | 平台 | 会员管理、广告审核、兴趣档案修正、全量广告列表 |
| `advertiser1` | `ADVERTISER` | 优选商城（mall） | **不建广告、不传素材**；只管投放应答规则（投哪些位 + 投给谁）、下线、分站点数据、驳回后改内容重投 |
| `publisher1` | `PUBLISHER` | 今日快讯（news） | 只启停新闻站广告位（`news_banner` / `news_sidebar`），看分位数据与结算单 |
| `publisher2` | `PUBLISHER` | 闪影视频（video） | 只启停视频站广告位（`video_preroll` / `video_feed`），看分位数据与结算单 |

三个前端登录同一平台后端（8081）：`web/platform-web` 按角色渲染菜单与路由（越权访问会被守卫送回本角色首页）。

```powershell
# 1. 准备环境变量（.env 已被 gitignore，绝不提交）
Copy-Item .env.example .env
#    编辑 .env，填上本机 MySQL 的 root 密码

# 2. 初始化 4 个库 + 建表 + 种子数据（幂等，可重复执行）
cmd /c scripts\init-db.cmd

# 3. 校验库与种子数据
cmd /c scripts\verify-db.cmd

# 4. 构建
cmd /c scripts\mvn21.cmd -B -DskipTests package

# 5. 启动四个应用（分别在四个终端执行，工作目录为各自模块目录）
& "C:\Program Files\Java\jdk-21\bin\java.exe" -jar target\ad-platform-1.0.0.jar    # ad-platform
& "C:\Program Files\Java\jdk-21\bin\java.exe" -jar target\ad-mall-1.0.0.jar        # ad-mall
& "C:\Program Files\Java\jdk-21\bin\java.exe" -jar target\ad-media-news-1.0.0.jar  # ad-media-news
& "C:\Program Files\Java\jdk-21\bin\java.exe" -jar target\ad-media-video-1.0.0.jar # ad-media-video
```

在 IDEA 里也可以直接运行四个 `*Application` 主类（记得把 Project SDK 设为 JDK 21）。

前端在 `web/` 下：

```powershell
cd web
npm install --ignore-scripts --cache .npm-cache
npm run dev -w mall-web      # 5173  电商站
npm run dev -w platform-web  # 5174  平台（只绑 localhost）
npm run dev -w news-web      # 5175  新闻站
npm run dev -w video-web     # 5176  视频站
```

## 八、测试

```powershell
cmd /c scripts\mvn21.cmd -B test          # 全仓后端：5 个模块 276 个用例
cmd /c scripts\mvn21.cmd -B -pl ad-platform -am test   # 只跑某个模块
npm --prefix web run test:unit            # 前端：4 个应用 87 个用例（Vitest + jsdom）
```

测试策略：纯函数用真单测（打分公式、计费规则、状态机、JWT/签名）；跨站调用用 JDK 内置 `HttpServer` 起桩服务 + `@DynamicPropertySource` 注入地址（媒体站的绑定测试也走桩，不依赖 8081 真实平台）；降级路径用不可达地址（`http://127.0.0.1:1`）验证；数据库相关用例打 `@Tag("db")`。

### 投放应答语义（v1.1 定稿，按这个理解代码）

- **投放 = 对媒体请求的应答**：素材/出价/预算/排期在电商站提交，归平台审核；**投到哪个位、投给谁**由广告主在平台自助配置（`slot_codes` + `target_json`），保存即生效、**不需要重新审核**。
- **每条广告可投多个站点，但每个站点至多 1 个广告位**（后端 `PlacementService` 校验，前端按站点单选先拦）。
- **没配置的广告位，任何路径都不会出现该广告**，包括兜底路径；位被媒体关闭时不顶替、返回占位素材。
- 相关性（`match`，默认门槛 `adput.platform.min-match=0.3`，可用 `ADPUT_MIN_MATCH` 覆盖）是**门槛**不是排序项：不过门槛的广告不参投，直接走兜底。
- 单次请求返回条数 = 该广告位的 `capacity`（默认 1）。
- 打分公式 `score = 100 × (0.6·match + 0.2·bidNorm + 0.2·ctrNorm)`；同一层内排序优先「命中标签最近浏览过的」。
- **占位素材（`fallback=true`）不上报、不计费**；计费只认真实曝光/点击事件。

## 九、主要接口

| 编号 | 接口 | 说明 |
|---|---|---|
| API-01 | `POST /openapi/identity/issue` | 站点首登换全局 UID + 跨站票据 |
| API-02 | `POST /openapi/identity/verify` | 票据校验 |
| API-03 | `POST /openapi/behavior/browse` | 行为上报（行为 → 兴趣标签） |
| API-05/06 | `/openapi/interest/**` | 兴趣档案查询与人工修正 |
| API-07 | `POST /openapi/ad/submit` | 广告提交/驳回重投 |
| API-08 | `POST /openapi/ad/audit` | 审核通过/驳回 |
| API-09 | `GET /openapi/ad/serve` | 投放：按位过滤 → 相关性门槛 → 打分 TopN（条数 = 该位 `capacity`），空则返回占位素材 |
| API-10 | `POST /openapi/ad/event/batch` | 曝光/点击批量上报（幂等 + 计费） |
| API-11 | `GET /openapi/stat/ad/{adId}` | 广告效果（按日，缺失补 0） |
| API-12 | `GET /openapi/settlement/daily` | 媒体日结单 |
| API-M1 | `POST /openapi/identity/merge` | 跨站账号合并：把旧 UID 的兴趣合并进电商 UID |
| API-PA1 | `GET /api/advertiser/ad/page` | 广告主：我的广告分页（只返回本会员） |
| API-PA2 | `PUT /api/advertiser/ad/{adId}/placement` | 广告主：投放应答规则（`slotCodes[]` + `target`），不重审 |
| API-PA3 | `POST /api/advertiser/ad/offline` | 广告主：下线自己的广告 |
| API-PA4 | `GET /api/advertiser/stat` | 广告主：按站点拆分的曝光/点击/消耗/邀请/未填充 |
| API-PA5 | `PUT /api/advertiser/ad/{adId}` | 广告主：改被驳回广告的内容并重投 |
| API-PA6 | `GET /api/advertiser/slots` | 广告主：可选广告位目录（按站点分组用） |
| API-PB1 | `GET /api/publisher/slots` | 媒体：我的广告位（含 `capacity` / `status`） |
| API-PB2 | `PUT /api/publisher/slots/{slotCode}/status` | 媒体：启停自己的广告位（跨站点位 40301） |
| API-PB3 | `GET /api/publisher/stat` | 媒体：按广告位/日期的曝光、点击、请求数、未填充率 |
| API-PB4 | `GET /api/publisher/settlement` | 媒体：本站结算单（按日） |

`/api/**` 走 JWT（`Authorization: Bearer`，`@RequireRole` 按角色限权，数据范围再按 JWT 里的 `memberId` 收窄）。

跨站接口统一要求 `X-Site-Code / X-Ts / X-Nonce / X-Sign`（可选 `X-Uid`），签名算法 `Base64URL(HMAC_SHA256(secret, siteCode|uid|ts|nonce))`，时间窗 ±300 秒，nonce 由 `api_nonce` 唯一键防重放。

媒体站对读者的接口：`/api/reader/register`、`/api/reader/login`、`/api/reader/bind`（视频站为 `/api/viewer/**`）；电商站：`/api/mall/register`、`/api/mall/login`、`/api/mall/me`。

## 十、文档（本地留存，不纳入版本库）

设计与验收文档放在本地 `docs/` 目录，已由 `.gitignore` 排除；仓库只保留代码、脚本与部署说明。

| 文档（本地 `docs/` 下） | 内容 |
|---|---|
| `多站点广告精准投放生态圈-项目实现方案.md` | 需求分析、12 张数据流图、体系架构、每个模块的输入输出与接口契约、DDL 与隔离性检查 |
| `广告系统逻辑说明.md` | 投放、画像、绑定、计费的业务逻辑说明 |
| `superpowers/plans/2026-12-11-ad-ecosystem.md` | 23 个可执行任务，每个任务含验收命令 |
| `验收说明.md` | 已完成任务的验收证据、关键设计取舍、端到端演示脚本 |
| `测试路线-全链路.md` | 全链路验证步骤与演示账号 |
| `部署手册.md` | 环境要求、五步部署、验收命令、IDEA 配置、常见问题 |

## 十一、安全与合规约定

- 数据库密码只存在于本机 `.env`（gitignore），示例见 `.env.example`
- 站点密钥按站点隔离：媒体站拿不到平台密钥，也拿不到其它站点密钥
- 广告素材接口不返回出价、得分、预算等商业敏感字段
- 演示口令统一为 `Admin@123`，仅用于本地实验环境

## 一键起停与端到端验收

后端打包完成后，用三个脚本完成验收（本机执行策略为 Restricted，故都提供了 `.cmd` 包装）：

```powershell
scripts\start-all.cmd        # 起 4 个服务（platform 先），等到 8080~8083 全部可连
scripts\e2e.cmd              # SC-01~SC-15 端到端业务闭环，全绿输出 E2E_PASSED
scripts\check-isolation.cmd  # NFR-07 站点隔离静态自检
scripts\bench.cmd            # NFR-01 投放接口冒烟（200 请求）
scripts\check-cloud.cmd      # 已部署环境冒烟：默认打 http://43.142.11.3:8002
scripts\deploy-prepare.cmd   # 发版前生成「本期填写块」（jar 指纹/前端产物/迁移脚本）
scripts\seed-baseline.cmd    # 一键基线：reset + seed + 清绑定/事件
scripts\reset-baseline.cmd   # 清终端用户侧数据，保留平台账号/商家/商品/广告
scripts\reset-demo-data.cmd  # 重置本机演示数据：清空后由电商站提交、平台审核生成基线广告
scripts\stop-all.cmd         # 停服
```

`mvn test` 跑完会自动清理自己插入的行（`AdDbTestSupport` / `MallDbTestSupport`：
用例前记每张表最大 id，结束后删掉更大的行），所以本机开发库里不会再留下「测试广告」「商城投放…」这类残留。

`check-cloud.cmd` 会依次验：四个角色登录（带 `Origin`，顺便验跨域白名单）、广告主广告位目录与分站数据、
媒体只能看到自己站点的位、跨角色一律 40301、管理端分页，全绿输出 `CLOUD_CHECK_PASSED`；
需要换环境时加 `-Base http://<host>:<port>`。

部署细节、启动顺序、IDEA 配置与常见问题见本地 `docs/部署手册.md`（不纳入版本库）。
