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
| `ad-common` | — | — | 跨站契约：统一响应体、错误码、HMAC 签名、JWT 编解码、状态机常量、DTO |

## 四、技术栈

JDK 21 · Spring Boot 3.3.0 · MyBatis-Plus 3.5.7 · MySQL 8.0 · JUnit 5 + MockMvc + JsonPath · BCrypt（`spring-security-crypto`）
Maven 使用项目内包装 `scripts/mvn21.cmd`（临时把 `JAVA_HOME` 指向 JDK 21，**不改全局环境变量**），依赖仓库放在项目内 `.m2repo/`。

### 日志与链路追踪

- 4 个服务都用 Logback 输出 **JSON 单行**日志，写到各自工作目录下的 `logs/<app>-info.log`（14 天）与 `logs/<app>-error.log`（30 天），同时输出到 stdout（systemd journald / `start-all.cmd` 重定向可看）。
- 每个请求进入时，`TraceIdFilter` 读取或生成 `X-Trace-Id` 写入 MDC 并回写响应头；响应体 `ApiResult.traceId` 同步回填（`TraceIdResponseAdvice`），前端 F12 里能直接看到。
- 站点之间调平台时（`RestClient` 出站）自动带 `X-Trace-Id`，可以按同一个号把电商/图文/视频与平台的日志串起来。
- 查日志：`grep '"traceId":"<traceId>"' logs/*.log`（Windows：`Select-String -Path logs\*.log -Pattern '"traceId":"<traceId>"'`）。

## 五、快速开始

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

## 六、测试

```powershell
cmd /c scripts\mvn21.cmd -B test          # 全仓后端：5 个模块 276 个用例
cmd /c scripts\mvn21.cmd -B -pl ad-platform -am test   # 只跑某个模块
npm --prefix web run test:unit            # 前端：4 个应用 87 个用例（Vitest + jsdom）
```

测试策略：纯函数用真单测（打分公式、计费规则、状态机、JWT/签名）；跨站调用用 JDK 内置 `HttpServer` 起桩服务 + `@DynamicPropertySource` 注入地址；降级路径用不可达地址（`http://127.0.0.1:1`）验证；数据库相关用例打 `@Tag("db")`。

### 投放应答语义（v1.1 定稿，按这个理解代码）

- **投放 = 对媒体请求的应答**：素材/出价/预算/排期在电商站提交，归平台审核；**投到哪个位、投给谁**由广告主在平台自助配置（`slot_codes` + `target_json`），保存即生效、**不需要重新审核**。
- **每条广告可投多个站点，但每个站点至多 1 个广告位**（后端 `PlacementService` 校验，前端按站点单选先拦）。
- **没配置的广告位，任何路径都不会出现该广告**，包括兜底路径；位被媒体关闭时不顶替、返回占位素材。
- 相关性（`match`，默认门槛 `adput.platform.min-match=0.3`，可用 `ADPUT_MIN_MATCH` 覆盖）是**门槛**不是排序项：不过门槛的广告不参投，直接走兜底。
- 单次请求返回条数 = 该广告位的 `capacity`（默认 1），排序见打分公式 `score = 100 × (0.6·match + 0.2·bidNorm + 0.2·ctrNorm)`。
- **占位素材（`fallback=true`）不上报、不计费**；计费只认真实曝光/点击事件。

## 七、主要接口

| 编号 | 接口 | 说明 |
|---|---|---|
| API-01 | `POST /openapi/identity/issue` | 站点首登换全局 UID + 跨站票据 |
| API-02 | `POST /openapi/identity/verify` | 票据校验 |
| API-05/06 | `/openapi/interest/**` | 兴趣档案查询与人工修正 |
| API-07 | `POST /openapi/ad/submit` | 广告提交/驳回重投 |
| API-08 | `POST /openapi/ad/audit` | 审核通过/驳回 |
| API-09 | `GET /openapi/ad/serve` | 投放：按位过滤 → 相关性门槛 → 打分 TopN（条数 = 该位 `capacity`），空则返回占位素材 |
| API-10 | `POST /openapi/ad/event/batch` | 曝光/点击批量上报（幂等 + 计费） |
| API-11 | `GET /openapi/stat/ad/{adId}` | 广告效果（按日，缺失补 0） |
| API-12 | `GET /openapi/settlement/daily` | 媒体日结单 |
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

## 八、文档（本地留存，不纳入版本库）

设计与验收文档放在本地 `docs/` 目录，已由 `.gitignore` 排除；仓库只保留代码、脚本与部署说明。

| 文档（本地 `docs/` 下） | 内容 |
|---|---|
| `多站点广告精准投放生态圈-项目实现方案.md` | 需求分析、12 张数据流图、体系架构、每个模块的输入输出与接口契约、DDL 与隔离性检查 |
| `superpowers/plans/2026-12-11-ad-ecosystem.md` | 23 个可执行任务，每个任务含验收命令 |
| `验收说明.md` | 已完成任务的验收证据、关键设计取舍、端到端演示脚本 |
| `部署手册.md` | 环境要求、五步部署、验收命令、IDEA 配置、常见问题 |

## 九、目录结构

```
ad-common/      跨站契约（无业务逻辑、无数据访问）
ad-platform/    广告平台
  └ com/adput/platform/
      advertiser/   广告主工作台（Controller/Service/Mapper/View，/api/advertiser/**）
      publisher/    媒体工作台（Controller/Service/Mapper/View，/api/publisher/**）
      ad/           广告与广告位、投放位置校验（PlacementService / SlotCodesParser）
      match/        召回 RecallService、打分 MatchService、兜底 FallbackService、投放 AdServeController
ad-mall/        电商站
ad-media-news/  新闻媒体站
ad-media-video/ 短视频媒体站
web/            四个 Vue3 前端（npm workspaces，根目录跑一次 test:unit 全测）
  └ platform-web/src/
      views/advertiser/  我的广告 / 投放配置 / 我的数据
      views/publisher/   我的广告位 / 我的数据 / 结算单
deploy/sql/     5 个库脚本 + v1.1 迁移（05-v1.1.sql，幂等）+ 种子（90-seed.sql）
scripts/        初始化、校验、构建、起停、e2e、隔离自检脚本
docs/           设计文档与计划（本地留存，不纳入版本库）
```

## 十、安全与合规约定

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
scripts\seed-baseline.cmd    # 一键基线：reset + seed + 清绑定/事件（6 个商品各一条在线广告，0 绑定 0 事件）
scripts\reset-demo-data.cmd  # 重置本机演示数据：清空后由电商站提交、平台审核生成基线广告
scripts\stop-all.cmd         # 停服
```

`mvn test` 跑完会自动清理自己插入的行（`AdDbTestSupport` / `MallDbTestSupport`：
用例前记每张表最大 id，结束后删掉更大的行），所以本机开发库里不会再留下「测试广告」「商城投放…」这类残留。

`check-cloud.cmd` 会依次验：四个角色登录（带 `Origin`，顺便验跨域白名单）、广告主广告位目录与分站数据、
媒体只能看到自己站点的位、跨角色一律 40301、管理端分页，全绿输出 `CLOUD_CHECK_PASSED`；
需要换环境时加 `-Base http://<host>:<port>`。

实测（2026-12-14，v1.1 收尾）：后端 `Tests run: 204`（14/27/124/20/19）、前端 `47 passed`、
`E2E_PASSED (SC-01..SC-15)`（连续两次实跑）、`ISOLATION_CHECK_PASSED`、
`ok=200/200 failed=0 elapsed=1.98s throughput=100.8 req/s`。部署细节、启动顺序、IDEA 配置与常见问题见本地
`docs/部署手册.md`（不纳入版本库）。