# 多站点广告精准投放生态圈 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现 4 个相互独立的网站应用（电商站 8080 / 广告平台 8081 / 新闻站 8082 / 短视频站 8083，各自独立库），打通「浏览采集 → 兴趣档案 → 定向召回 → 曝光点击 → 计费结算」闭环，使同一个人在媒体站看到与其电商浏览相关的广告。

**Architecture:** Spring Boot 3 多模块工程（1 个聚合父 POM + 5 个模块），4 个应用各自独立进程、独立数据源、独立端口；跨站只走 HTTP + HMAC 签名票据；用户兴趣档案只存平台；平台不反向调用任何站点。

**Tech Stack:** JDK 21、Spring Boot 3.3.5、MyBatis-Plus 3.5.7、MySQL 8.0、JUnit 5 + MockMvc、Vue 3 + Vite + Element Plus + Vitest、PowerShell 脚本。

**Spec:** `docs/多站点广告精准投放生态圈-项目实现方案.md`（下称「方案」；本计划中的「见方案 §x.y」即指该文件章节）

---

## Global Constraints

以下约束对**每个任务**都生效，不再逐条重复：

- **JDK 21（只在本项目内生效，不改任何全局环境变量）**：本机 `JAVA_HOME` 仍指向 JDK 26，**保持不动**。所有 Maven 命令一律走项目内包装脚本 `.\scripts\mvn21.cmd`——它在自己的子进程里把 `JAVA_HOME` 指向 `C:\Program Files\Java\jdk-21` 再调用 `mvn`，脚本退出即失效，不污染当前 shell，也不写用户/系统环境变量。**主入口用 `.cmd`**：本机是 Windows PowerShell 5.1 且执行策略 `RemoteSigned`，未签名 `.ps1` 会被拒（`UnauthorizedAccess`），`.cmd` 不受执行策略限制；`.ps1` 版本保留给 `-ExecutionPolicy Bypass` 或 PS7 环境。IDE 中把**本项目的 Project SDK** 设为 21（仅该项目生效，写在 `.idea/` 里）。**禁止直接执行裸 `mvn`。**
- 版本：Spring Boot **3.3.0**（本机缓存已有；3.3.5 需从 central 下载，实测约 1KB/s，暂用 3.3.0）、MyBatis-Plus **3.5.7**（`mybatis-plus-spring-boot3-starter`）、MySQL 驱动 **8.0.33**、`maven.compiler.release=21`。
- **不使用 Lombok**（避免 JDK 版本耦合：实体手写 getter/setter，DTO 用 `record`）。
- **不使用 Redis、不使用 Docker**（本机均无）。nonce 去重用表 `api_nonce`；缓存用 Caffeine 或 `ConcurrentHashMap`。
- **Maven 本地仓库在项目内**：`.mvn/maven.config` 固定 `-Dmaven.repo.local=.m2repo`（DSH 沙箱只允许写工作区，写 `~/.m2` 会 `AccessDeniedException`）；首次可用 `robocopy %USERPROFILE%\.m2\repository .m2repo /E` 从本机缓存播种。
- **不使用 actuator**：就绪判断统一为「端口可连 + 日志出现 `Started <App>`」。
- **测试 Mock 机制**：Mockito 一律用 subclass mock maker（`src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker` 内容 `mock-maker-subclass`），沙箱内 inline mock maker 无法 self-attach。
- 数据库：本机 MySQL 8.0 @ `127.0.0.1:3306`，5 个库 `ad_mall` / `ad_platform` / `ad_news` / `ad_video` / `ad_test`；账号密码从 `.env` 读取（模板 `.env.example`）。
- 端口固定：mall **8080**、platform **8081**、news **8082**、video **8083**。
- **禁止跨库 SQL**：每个应用只允许一个 `DataSource`；代码中不得出现 `ad_platform.` 之类库名前缀（见方案 §5.5）。
- 统一响应体 `{code,msg,data,traceId}`；错误码取值见方案 §4.1.2（0/40001/40002/40101/40102/40103/40104/40301/40401/40901/42901/50001/50002/50301）。
- 金额 `DECIMAL(12,4)`（Java 用 `BigDecimal`，禁止 `double` 参与金额运算）；时间格式 `yyyy-MM-dd HH:mm:ss`，时区 `Asia/Shanghai`。
- 包名 `com.adput.{common|platform|mall|news|video}`；测试方法命名 `被测方法_条件_期望`。
- 跨站调用必须带 `X-Site-Code` / `X-Ts` / `X-Nonce` / `X-Sign` 四个头（签名算法见方案 §4.1.3）。
- 提交信息格式 `feat|fix|test|docs|chore: 中文摘要`，**每个任务结束提交一次**。
- 集成测试（`@Tag("db")`）需要真实 MySQL，默认不随 `mvn test` 执行；显式运行用 `-Dgroups=db`。

---

## Review Focus

方案是愿景文档，以下 5 类输入它没有逐条规定，但最可能让使用者踩坑。每一项都已在某个任务的测试步骤里钉住：

1. **URL 票据参数缺失或被破坏**（uid 为空、被截断、非法字符）→ 媒体站应返回空/兜底广告且 **HTTP 200**，绝不能 500 或白屏。见任务 13。
2. **平台不可达/超时**（连接拒绝、慢响应）→ 媒体站必须在 ≤3s 内降级为兜底/占位，正文不受影响。见任务 13、22。
3. **同一 `eventId` 并发重复到达** → 只能计费一次，且不能因唯一键冲突抛 500。见任务 15。
4. **时间边界**：排期刚结束的那一秒、跨天 23:59:59 的事件归属 → 不得越界召回，结算日不得算错。见任务 12、18。
5. **非法素材地址**（`javascript:` / `data:` / 非 http(s)）→ 提交阶段必须拒绝，不得进入投放与渲染链路。见任务 9。

---

## 任务总览

| # | 任务 | 里程碑 | 依赖 | 关键验收 |
|---|---|---|---|---|
| 1 | 仓库骨架与父 POM | M0 | — | 4 端口 `/actuator/health` = UP |
| 2 | ad-common 契约包 | M0 | 1 | 签名/错误码单测通过 |
| 3 | 四库 DDL 与种子数据 | M0 | 1 | 脚本可重复执行，种子计数正确 |
| 4 | 平台身份中心（API-01/02） | M1 | 2,3 | 幂等 UID、验签失败 40101、重放 42901 |
| 5 | 平台会员与账号 + JWT + RBAC | M1 | 4 | 登录/越权/密钥只返回一次 |
| 6 | 电商站账号与商品类目 | M2 | 4,5 | 跨站 UID 一致、商家隔离 |
| 7 | 电商站浏览采集与上报重试 | M2 | 6 | 上报不阻塞详情页、失败可重试 |
| 8 | 平台行为接收与兴趣档案 | M2 | 4,7 | 权重公式、上限 100、人工修正 |
| 9 | 平台广告/广告位/状态机 | M3 | 5 | 提交即 AUDITING、非法 URL 拒绝 |
| 10 | 平台广告审核 | M3 | 9 | 通过/驳回/重复审核 40901 |
| 11 | 电商站广告创建与看板 | M3 | 9,10 | 提交透传、看板与平台一致 |
| 12 | 平台广告检索（核心） | M5 | 8,9,10 | 相关广告排第一、TopN、兜底 |
| 13 | 新闻站接入与广告位 | M4 | 12 | 降级不报错、缺 uid 不 500 |
| 14 | 短视频站贴片广告 | M4 | 12 | 贴片返回、无广告正常播放 |
| 15 | 平台事件接入与计费 | M5 | 9 | CPM/CPC 金额、幂等、频控 |
| 16 | 预算扣减与自动下线 | M5 | 15 | 并发不超支、耗尽即下线 |
| 17 | 媒体站上报与点击中转 | M5 | 15,16 | 302 跳转、批量上报、本地对账 |
| 18 | 日结与统计报表 | M6 | 16 | 金额对账一致、跨天归属正确 |
| 19 | 前端脚手架（4 应用） | M6 | 1 | `npm run build` 通过 |
| 20 | 平台管理端前端 | M6 | 5,8,10 | 会员/审核/兴趣三屏可用 |
| 21 | 电商站前端 | M6 | 6,7,11 | 商品/发布广告/看板 |
| 22 | 媒体两站前端 | M6 | 13,14,17 | 广告位异步渲染、超时占位 |
| 23 | 部署与端到端验收 | M6 | 全部 | SC-01～SC-10 脚本全绿 |

**并行建议**：任务 6/7 与 8 可并行（不同应用）；任务 13/14 可并行；任务 15/16 顺序不可换；任务 18 之后才能做报表前端。

---

### Task 1: 仓库骨架与父 POM

**Files:**
- Create: `pom.xml`（聚合父 POM，`packaging=pom`，`<modules>` 列 5 个模块）
- Create: `ad-common/pom.xml`、`ad-mall/pom.xml`、`ad-platform/pom.xml`、`ad-media-news/pom.xml`、`ad-media-video/pom.xml`
- Create: `ad-platform/src/main/java/com/adput/platform/AdPlatformApplication.java`（其余 3 个应用同构：`AdMallApplication`、`NewsApplication`、`VideoApplication`）
- Create: 各应用 `src/main/resources/application.yml`（端口、datasource）
- Create: `ad-platform/src/test/java/com/adput/platform/ApplicationContextTest.java`（其余 3 个应用各一份）
- Create: `scripts/mvn21.ps1`、`scripts/mvn21.cmd`、`.env.example`、`.gitignore`

**Interfaces:**
- Produces: 4 个可启动应用；Maven 模块名 `ad-common`/`ad-mall`/`ad-platform`/`ad-media-news`/`ad-media-video`；`scripts/mvn21.ps1` 被后续所有任务使用。

- [ ] **Step 0: 初始化 Git 仓库与 `.gitignore`**

工作区目前**不是** git 仓库，后续每个任务的提交步骤都依赖它。先建仓库并忽略构建产物与密钥：`.gitignore` 至少包含 `target/`、`node_modules/`、`dist/`、`logs/`、`.env`、`.idea/`、`*.iml`。

Run: `git init; git add .gitignore; git commit -m "chore: 初始化仓库与忽略规则"`
Expected: `git rev-parse --is-inside-work-tree` 输出 `true`

- [ ] **Step 1: 写父 POM 与 5 个子 POM**

父 POM 关键内容：`<packaging>pom</packaging>`、`<java.version>21</java.version>`、`<maven.compiler.release>21</maven.compiler.release>`、`spring-boot-starter-parent` 3.3.5 作为 parent、`dependencyManagement` 管 MyBatis-Plus 3.5.7 与 mysql-connector-j 8.0.33。子模块 POM 依赖 `spring-boot-starter-web`、`spring-boot-starter-validation`、`spring-boot-starter-actuator`、`mybatis-plus-spring-boot3-starter`、`mysql-connector-j`、`spring-boot-starter-test`；`ad-*` 四个应用模块额外依赖 `ad-common`。

同时写项目内 JDK 包装脚本——**这是本项目使用 JDK 21 的唯一方式，不改任何系统/用户环境变量**。`$env:` 的赋值只作用于该子进程，脚本退出即消失：

```powershell
# scripts/mvn21.ps1
$ErrorActionPreference = 'Stop'
$jdk21 = 'C:\Program Files\Java\jdk-21'
if (-not (Test-Path "$jdk21\bin\javac.exe")) { throw "未找到 JDK 21：$jdk21" }
$env:JAVA_HOME = $jdk21
$env:PATH = "$jdk21\bin;$env:PATH"
& mvn @args
exit $LASTEXITCODE
```

```bat
:: scripts/mvn21.cmd  （给 cmd / IDEA External Tools 用）
@echo off
setlocal
set "JAVA_HOME=C:\Program Files\Java\jdk-21"
set "PATH=%JAVA_HOME%\bin;%PATH%"
call mvn %*
exit /b %ERRORLEVEL%
```

IDE 侧：IntelliJ IDEA → `File | Project Structure | Project` → SDK 选 **21**。这个选择只写进本项目 `.idea/misc.xml`，不影响其它工程，也不改动 `JAVA_HOME`。

- [ ] **Step 2: 写 4 个启动类与 `application.yml`**

每个 `application.yml` 只配自己的库（`jdbc:mysql://${DB_HOST:127.0.0.1}:${DB_PORT:3306}/ad_platform`），`server.port` 对应 8081/8080/8082/8083，`management.endpoints.web.exposure.include=health`。

- [ ] **Step 3: 写 4 个 `contextLoads` 测试并运行（应失败）**

```java
@SpringBootTest
class ApplicationContextTest {
    @Test void contextLoads() { }
}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test`
Expected: FAIL（`spring-boot-starter` 相关 Bean 或 datasource 缺失导致上下文起不来）

- [ ] **Step 4: 补齐配置让上下文启动（datasource 懒连接、MyBatis-Plus 关闭 banner）并重跑**

Run: `.\scripts\mvn21.cmd -q test`
Expected: BUILD SUCCESS，4 个模块测试全通过

- [ ] **Step 5: 启动 platform 验证端口与启动日志**

Run（后台）: `.\scripts\mvn21.cmd -B -DskipTests package`，再用 `"C:\Program Files\Java\jdk-21\bin\java.exe" -jar "ad-platform\target\ad-platform-1.0.0.jar"` 启动（jar 路径含空格，`-jar` 的值必须加引号）
Run: 轮询端口——`Test-NetConnection 127.0.0.1 -Port 8081`
Expected: 端口可连 = `True`，且启动日志出现 `Started AdPlatformApplication`；随后停掉进程

- [ ] **Step 6: Commit**

```bash
git add pom.xml */pom.xml ad-*/src scripts .env.example .gitignore
git commit -m "feat: 初始化五模块工程骨架与四应用启动配置"
```

---

### Task 2: ad-common 契约包（统一响应体、错误码、签名、常量）

**Files:**
- Create: `ad-common/src/main/java/com/adput/common/api/ApiResult.java`、`ErrorCode.java`
- Create: `ad-common/src/main/java/com/adput/common/sign/SignUtil.java`
- Create: `ad-common/src/main/java/com/adput/common/constant/AdStatus.java`、`EventType.java`、`BillingType.java`、`Role.java`、`SiteCode.java`
- Test: `ad-common/src/test/java/com/adput/common/sign/SignUtilTest.java`、`api/ApiResultTest.java`、`constant/AdStatusTest.java`

**Interfaces:**
- Produces:
  - `ApiResult<T>`：`static <T> ApiResult<T> ok(T data)`、`static <T> ApiResult<T> fail(ErrorCode ec)`、`static <T> ApiResult<T> fail(ErrorCode ec, String msg)`，字段 `code/msg/data/traceId`（record 即可）。
  - `ErrorCode` 枚举：`OK(0)`、`PARAM_INVALID(40001)`、`BIZ_RULE(40002)`、`SIGN_INVALID(40101)`、`TICKET_EXPIRED(40102)`、`SITE_SECRET_INVALID(40103)`、`SITE_DISABLED(40104)`、`NO_PERMISSION(40301)`、`NOT_FOUND(40401)`、`STATE_CONFLICT(40901)`、`RATE_LIMITED(42901)`、`INTERNAL_ERROR(50001)`、`DEPENDENCY_UNAVAILABLE(50002)`、`NO_AD(50301)`。
  - `SignUtil.sign(String secret, String siteCode, String uid, long ts, String nonce) -> String`（`Base64URL(HMAC-SHA256(secret, siteCode|uid|ts|nonce))`）；`SignUtil.verify(...)` 同参 + `String sign` 返回 `boolean`；常量 `WINDOW_MS = 300_000L`。
  - `AdStatus` 枚举带 `canTransitionTo(AdStatus target)`；`EventType{IMPRESSION,CLICK}`；`BillingType{CPM,CPC}`；`Role{ADMIN,ADVERTISER,PUBLISHER}`；`SiteCode.MALL="mall"` 等。

- [ ] **Step 1: 写失败测试**

```java
class SignUtilTest {
    private static final String SECRET = "s3cr3t";
    @Test void sign_相同入参_签名稳定() { /* 两次调用相等 */ }
    @Test void verify_篡改uid_验签失败() { /* 用 uid=A 签，用 uid=B 验 -> false */ }
    @Test void verify_篡改nonce_验签失败() { }
}
class AdStatusTest {
    @Test void canTransitionTo_待审到上线_允许() { assertTrue(AUDITING.canTransitionTo(ONLINE)); }
    @Test void canTransitionTo_待审到耗尽_拒绝() { assertFalse(AUDITING.canTransitionTo(EXHAUSTED)); }
    @Test void canTransitionTo_耗尽到上线_拒绝() { assertFalse(EXHAUSTED.canTransitionTo(ONLINE)); }
}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-common test`
Expected: FAIL（编译错误：`SignUtil` 不存在）

- [ ] **Step 2: 实现 `SignUtil` 与 `ErrorCode` / `ApiResult`**

用 `javax.crypto.Mac` + `Base64.getUrlEncoder().withoutPadding()`，比较用 `MessageDigest.isEqual`（防时序攻击）。

- [ ] **Step 3: 实现状态机与其余枚举**

`AUDITING→{ONLINE,REJECTED}`、`ONLINE→{OFFLINE,EXHAUSTED,EXPIRED}`、`REJECTED→{AUDITING}`、`OFFLINE→{AUDITING}`、`DRAFT→{AUDITING}`，其余转换一律 `false`。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-common test`
Expected: PASS（3 个测试类全绿）

- [ ] **Step 5: Commit**

```bash
git add ad-common
git commit -m "feat: 新增跨站契约包（响应体/错误码/HMAC签名/状态机）"
```

---

### Task 3: 四库 DDL 与种子数据

**Files:**
- Create: `deploy/sql/00-databases.sql`、`01-ad_platform.sql`、`02-ad_mall.sql`、`03-ad_news.sql`、`04-ad_video.sql`、`90-seed.sql`
- Create: `scripts/init-db.ps1`（读 `.env`，按序执行上述 SQL，可重复运行）、`scripts/verify-db.ps1`（计数断言）
- Test: 无 JUnit（本任务用脚本验收）

**Interfaces:**
- Consumes: 方案 §5.2～§5.4 的 DDL。
- Produces: 5 个库与全部表；种子数据：1 个 `ADMIN` 账号（`admin/Admin@123`）、4 个会员（mall、platform、news、video 各一，`app_secret` 固定值写入 `.env.example`）、4 个广告位（`news_banner`/`news_sidebar`/`video_preroll`/`video_feed`）、3 个一级类目 + 6 个二级类目、6 个商品、12 篇新闻、10 条视频。

- [ ] **Step 1: 写 5 个 SQL 文件**

全部使用 `CREATE DATABASE IF NOT EXISTS`、`CREATE TABLE IF NOT EXISTS`；表结构逐字段照抄方案 §5.2～§5.4（`member`、`sys_user`、`media_site`、`ad_slot`、`advertiser_ad`、`ad_audit_log`、`user_profile`、`user_interest`、`behavior_log`、`ad_request_log`、`ad_event`、`ad_stat_daily`、`settlement_daily`、`budget_ledger`、`api_nonce`、`mall` 的 `merchant/category/product/consumer/browse_log/ad_ref`、media 的 `reader/news_article/slot_page/event_local`、`viewer/video`）。

- [ ] **Step 2: 写 `init-db.ps1` 与 `.env.example`**

`.env.example` 含 `DB_HOST=127.0.0.1`、`DB_PORT=3306`、`DB_USER=root`、`DB_PASSWORD=`、`MALL_SECRET=...`、`PLATFORM_SECRET=...`、`NEWS_SECRET=...`、`VIDEO_SECRET=...`。脚本用 `mysql --user --password --host --port --execute` 或 `Get-Content | mysql` 执行每个文件，遇错 `exit 1`。

- [ ] **Step 3: 连续执行两次验证幂等**

Run: `Copy-Item .env.example .env; .\scripts\init-db.ps1; .\scripts\init-db.ps1`
Expected: 两次均 `exit 0`，第二次无 "table already exists" 报错中断

- [ ] **Step 4: 断言种子数据**

Run: `.\scripts\verify-db.ps1`
Expected 输出（每行都必须相等）：
```
ad_platform.member = 4
ad_platform.sys_user(ADMIN) = 1
ad_platform.ad_slot = 4
ad_mall.category >= 9
ad_mall.product >= 6
ad_news.news_article >= 12
ad_video.video >= 10
```

- [ ] **Step 5: Commit**

```bash
git add deploy/sql scripts/init-db.ps1 scripts/verify-db.ps1 .env.example
git commit -m "feat: 四库 DDL 与种子数据，附幂等初始化脚本"
```

---

### Task 4: 平台身份中心（API-01 / API-02 + 签名拦截器 + nonce 去重）

**Files:**
- Create: `ad-platform/.../identity/IdentityController.java`、`IdentityService.java`、`TicketService.java`
- Create: `ad-platform/.../identity/SignatureInterceptor.java`、`SiteAuthService.java`（按 `siteCode` 取 `app_secret` + 禁用校验）
- Create: `ad-platform/.../identity/nonce/ApiNonce.java`（实体）、`ApiNonceMapper.java`、`NonceService.java`
- Create: `ad-common/.../dto/IdentityIssueRequest.java`、`IdentityIssueResponse.java`、`IdentityVerifyRequest.java`
- Test: `IdentityServiceTest`、`SignatureInterceptorTest`（`@SpringBootTest` + `MockMvc`，`@Tag("db")`）

**Interfaces:**
- Consumes: `SignUtil`、`ErrorCode`、`member`/`user_profile` 表（任务 3）。
- Produces:
  - `POST /openapi/identity/issue` ← `IdentityIssueRequest{siteCode, localUserId, localUserName}` → `ApiResult<IdentityIssueResponse{uid, ticket, expireAt}>`
  - `POST /openapi/identity/verify` ← `IdentityVerifyRequest{siteCode, uid, ts, nonce}`（签名放请求头）→ `ApiResult<IdentityVerifyResponse{valid, uid, nickname}>`
  - `TicketService.issue(siteCode, localUserId, localUserName) -> IdentityIssueResponse`
  - `SignatureInterceptor` 注册路径 `/openapi/**`，校验失败按方案 §4.1.2 返回码。

- [ ] **Step 1: 写失败测试**

```java
@Test void issue_同一站点同一本地用户_返回同一uid() {}
@Test void issue_密钥错误_返回40103() {}
@Test void openapi_缺少签名头_返回40101() {}
@Test void openapi_同一nonce重放_返回42901() {}
@Test void verify_正确票据_返回validTrue() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: FAIL（401/404，控制器未实现）

- [ ] **Step 2: 实现 `SiteAuthService` 与 `SignatureInterceptor`**

按 `siteCode` 查 `member`，`status=0` 返回 40104；`Math.abs(now-ts) > WINDOW_MS` 返回 40102；验签失败 40101；`api_nonce` 唯一键插入冲突返回 42901（捕获 `DuplicateKeyException`）。

- [ ] **Step 3: 实现 UID 签发与票据**

`user_profile` 以 `(source_site, local_user_id)` 幂等 upsert；UID 形如 `U` + 6 位递增（从 100001 起，用 `SELECT ... FOR UPDATE` 或 `user_profile` 自增 id 推导），保证同一 `(siteCode, localUserId)` 永远同一 UID。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: PASS（5 个用例）

- [ ] **Step 5: 手工验证一次真实请求**

Run:
```powershell
$ts=[DateTimeOffset]::Now.ToUnixTimeMilliseconds(); $n='n1'
# 用 .env 的 PLATFORM_SECRET 计算签名后调用
Invoke-RestMethod -Method Post -Uri http://127.0.0.1:8081/openapi/identity/issue -Headers @{ 'X-Site-Code'='platform'; 'X-Ts'=$ts; 'X-Nonce'=$n; 'X-Sign'=$sign } -ContentType 'application/json' -Body '{"siteCode":"platform","localUserId":"1","localUserName":"admin"}'
```
Expected: `code=0` 且 `data.uid` 非空

- [ ] **Step 6: Commit**

```bash
git add ad-platform ad-common
git commit -m "feat: 平台身份中心与跨站签名拦截器"
```

---

### Task 5: 平台会员与账号（JWT 登录 + RBAC）

**Files:**
- Create: `ad-platform/.../member/MemberController.java`、`MemberService.java`、`MemberMapper.java`
- Create: `ad-platform/.../auth/AuthController.java`、`JwtService.java`、`RequireRole.java`（注解）、`AuthInterceptor.java`、`LoginUser.java`
- Test: `AuthFlowTest`（MockMvc，`@Tag("db")`）、`JwtServiceTest`（纯单测）

**Interfaces:**
- Consumes: `ApiResult`、`member`/`sys_user` 表。
- Produces:
  - `POST /api/auth/login` ← `{username, password}` → `ApiResult<{token, role, memberId}>`（JWT，HS256，`sub=userId`，`role` 声明，有效期 8h）
  - `POST /openapi/member/register`（管理员）→ `ApiResult<{memberCode, appSecret}>`（`appSecret` 仅此一次返回）
  - `GET /openapi/member/page?page&size` → 分页
  - 注解 `@RequireRole(Role.ADMIN)` 生效于 `/api/**` 与 `/openapi/**` 的管理类接口

- [ ] **Step 1: 写失败测试**

```java
@Test void login_正确口令_返回token与角色() {}
@Test void login_错误口令_返回40101() {}
@Test void register_非管理员_返回40301() {}
@Test void register_成功仅返回一次appSecret() {}
@Test void jwt_过期token_返回40102() {}   // 用生成已过期 token 的方式
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: FAIL

- [ ] **Step 2: 实现 `JwtService`（签发/解析/过期）与 `AuthInterceptor`**

密码校验用 `BCryptPasswordEncoder`（`spring-security-crypto` 单独依赖，不引入全家桶）。

- [ ] **Step 3: 实现会员注册与列表**

注册时 `member_code` 规则 `M_{SITE}_{3位序号}`，`appSecret` 用 `SecureRandom` 32 字节 Base64URL；写操作审计日志（可先在 `member` 表加 `updated_by`）。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-platform
git commit -m "feat: 平台会员管理与JWT登录鉴权"
```

---

### Task 6: 电商站账号与商品类目

**Files:**
- Create: `ad-mall/.../auth/MallAuthController.java`、`MallJwtService.java`、`PlatformIdentityClient.java`（调 API-01，2s 超时）
- Create: `ad-mall/.../product/CategoryController.java`、`ProductController.java`、`ProductService.java`、`ProductMapper.java`、`CategoryMapper.java`
- Create: `ad-mall/.../consumer/ConsumerController.java`、`ConsumerService.java`
- Test: `MallAuthTest`、`ProductIsolationTest`（`@Tag("db")`）

**Interfaces:**
- Consumes: 平台 API-01（任务 4）；`ad_mall` 表（任务 3）。
- Produces:
  - `POST /api/mall/login` ← `{username, password, userType: MERCHANT|CONSUMER}` → `ApiResult<{token, userType, uid}>`
  - `GET|POST|PUT|DELETE /api/mall/product`（商家，`@RequireRole(MERCHANT)`）
  - `GET /api/mall/product/{id}` → 详情（任务 7 在此加埋点）
  - `PlatformIdentityClient.issue(siteCode, localUserId, localUserName) -> IdentityIssueResponse`

- [ ] **Step 1: 写失败测试**

```java
@Test void consumerLogin_首次登录_绑定平台uid() {}
@Test void consumerLogin_二次登录_uid不变() {}
@Test void product_商家只能看到自己的商品() {}   // A 商家查不到 B 的商品，返回 40301
@Test void product_下架商品不出现在消费者列表() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-mall -am test -Dgroups=db`
Expected: FAIL

- [ ] **Step 2: 实现登录与 UID 绑定**

首次登录：`consumer.platform_uid` 为空 → 调 `PlatformIdentityClient.issue` → 回写；平台不可达时**登录仍成功**，`uid=null` 并在响应里带 `degraded=true`（不阻塞商家后台）。

- [ ] **Step 3: 实现类目与商品 CRUD**

商家隔离用 `merchant_id` 条件 + 拦截器注入的 `LoginUser.memberId`；重复商品名返回 40901。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-mall -am test -Dgroups=db`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-mall
git commit -m "feat: 电商站账号、全局UID绑定与商品类目管理"
```

---

### Task 7: 电商站浏览采集与异步上报重试

**Files:**
- Create: `ad-mall/.../behavior/BrowseLog.java`、`BrowseLogMapper.java`、`BrowseService.java`、`BehaviorReporter.java`（`@Async`）
- Create: `ad-mall/.../behavior/RetryJob.java`（`@Scheduled(fixedDelay=60000)`）
- Create: `ad-mall/.../config/AsyncConfig.java`
- Modify: `ad-mall/.../product/ProductController.java`（详情页调用 `BrowseService.record(...)`）
- Test: `BrowseReportTest`（`@SpringBootTest`，平台调用用 `MockRestServiceServer` 或伪实现 Bean）

**Interfaces:**
- Consumes: `PlatformIdentityClient` 同款签名工具（用 `ad-common` 的 `SignUtil` + `MALL_SECRET`）；平台 API-03（任务 8 提供，本任务用 stub）。
- Produces:
  - `BrowseService.record(long consumerId, long productId, int staySeconds)`：写 `browse_log`（`reported=0`）后异步触发上报
  - `BehaviorReporter.report(BrowseLog log)`：失败抛异常由 `RetryJob` 兜底
  - 指标：`browse_report_success_total` / `browse_report_fail_total`（`AtomicLong` 即可）

- [ ] **Step 1: 写失败测试**

```java
@Test void 详情页_写一条browseLog() {}
@Test void 详情页_平台不可达_仍200且under300ms() {}      // Review Focus #2 的近端兜底
@Test void 上报失败_retryCount递增且仍reported0() {}
@Test void 上报成功_reported置1() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-mall -am test`
Expected: FAIL

- [ ] **Step 2: 实现埋点与异步上报**

`@Async` + 独立线程池（`core=2,max=4,queue=1000`，拒绝策略 `CallerRunsPolicy` 之外用丢弃+计数）；上报超时 2s；`retry_count` 达到 5 后置 `reported=2`（放弃）并告警日志。

- [ ] **Step 3: 实现重试定时任务**

查 `reported=0 AND retry_count<5 AND created_at < now()-1min`，指数退避（按 `retry_count` 计算下次可重试时间，简单用 `last_try_at` 字段）。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-mall -am test`
Expected: PASS（4 个用例，含耗时断言）

- [ ] **Step 5: Commit**

```bash
git add ad-mall
git commit -m "feat: 商品浏览采集与异步重试上报"
```

---

### Task 8: 平台行为接收与兴趣档案（API-03/04/05）

**Files:**
- Create: `ad-platform/.../interest/BehaviorController.java`、`BehaviorService.java`、`BehaviorLogMapper.java`
- Create: `ad-platform/.../interest/InterestController.java`、`InterestService.java`、`UserInterestMapper.java`、`UserProfileMapper.java`
- Create: `ad-platform/.../interest/InterestWeightCalculator.java`（纯函数）
- Create: `ad-common/.../dto/BehaviorReportRequest.java`、`InterestTagDto.java`
- Test: `InterestWeightCalculatorTest`（纯单测）、`InterestFlowTest`（`@Tag("db")`）

**Interfaces:**
- Consumes: 签名（站点 `mall`）、`user_profile`/`user_interest`/`behavior_log`。
- Produces:
  - `POST /openapi/behavior/browse` ← `BehaviorReportRequest{siteCode, uid, itemId, itemName, categoryId, categoryName, keywords, staySeconds, eventTime}` → `ApiResult<{profileUpdated, changedTags[]}>`
  - `GET /openapi/interest/{uid}` → `ApiResult<{uid, tags[]}>`；`PUT /openapi/interest/{uid}`（管理员，`op=UPSERT|DELETE`）
  - `InterestWeightCalculator.calc(BigDecimal weight, LocalDateTime lastActiveAt, LocalDateTime now, BigDecimal alpha) -> BigDecimal`（`w*exp(-λΔt)+α`，λ=ln2/168h，上限 100）
  - `InterestService.tagsOf(String uid) -> List<InterestTagDto>`（后续任务 12 使用）

- [ ] **Step 1: 写失败测试**

```java
@Test void calc_168小时后_权重减半() {}
@Test void calc_超过上限_截断到100() {}
@Test void calc_首次行为_等于alpha() {}
@Test void browse_同一商品两次_权重递增且不超过100() {}
@Test void browse_非法uid_返回40401() {}
@Test void putInterest_删除标签_下次查询不再出现() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: FAIL

- [ ] **Step 2: 实现权重计算器（纯函数，先单测通过）**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dtest=InterestWeightCalculatorTest`
Expected: PASS

- [ ] **Step 3: 实现行为接收与档案读写**

`behavior_log` 落库；`user_interest` 以 `(uid, tag_type, tag_value)` upsert（`ON DUPLICATE KEY UPDATE`）；类目 α=1.0、关键词 α=0.8、`staySeconds>30` 时 α×1.5；`PUT` 写 `api_nonce` 之外不动，直接更新并记 `updated_by`。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-platform ad-common
git commit -m "feat: 行为接收与用户兴趣档案（含时间衰减权重）"
```

---

### Task 9: 平台广告、广告位与状态机（API-06/08/15/16）

**Files:**
- Create: `ad-platform/.../ad/AdController.java`、`AdService.java`、`AdMapper.java`、`AdSlotController.java`、`AdSlotService.java`、`AdSlotMapper.java`
- Create: `ad-platform/.../ad/TargetParser.java`（`target_json` 与 `AdTarget` record 互转）
- Create: `ad-common/.../dto/AdSubmitRequest.java`、`AdTarget.java`
- Test: `AdSubmitTest`、`AdSlotTest`（`@Tag("db")`）

**Interfaces:**
- Consumes: 会员/账号（任务 5）、`AdStatus`（任务 2）。
- Produces:
  - `POST /openapi/ad/submit` ← `AdSubmitRequest`（字段见方案 §4.4.4）→ `ApiResult<{adId, status}>`
  - `GET /openapi/ad/page?status&memberId&page&size` → 分页
  - `POST /openapi/ad/offline` ← `{adId, operatorId}` → `ApiResult<{status}>`
  - `POST /openapi/slot/register` ← `{siteCode, slotCode, pageType, form, width, height, billingDefault, floorPrice}` → `ApiResult<{slotId}>`
  - `AdService.get(long adId) -> Ad`；`AdMapper.selectOnlineCandidates(LocalDateTime now)`

- [ ] **Step 1: 写失败测试**

```java
@Test void submit_成功_状态为AUDITING且余额等于预算() {}
@Test void submit_预算低于10_返回40002() {}
@Test void submit_javascript落地页_返回40002() {}        // Review Focus #5
@Test void submit_定向四维全空_返回40002() {}
@Test void offline_审核中广告_返回40901() {}
@Test void slotRegister_重复slotCode_返回40901() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: FAIL

- [ ] **Step 2: 实现提交与校验**

`landingUrl`/`creativeUrl` 只接受 `http(s)://`（用 `URI.create(...).getScheme()` 判断并拒绝 `javascript:`/`data:`）；`target` 四维全空视为无定向 → 拒绝（方案 §4.4.4）。

- [ ] **Step 3: 实现广告位注册与分页查询**

`slotCode` 与 `siteCode` 必须匹配已注册 `media_site`；`floorPrice` 默认 0。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-platform ad-common
git commit -m "feat: 广告提交、广告位注册与状态机"
```

---

### Task 10: 平台广告审核（API-07）

**Files:**
- Create: `ad-platform/.../audit/AuditController.java`、`AuditService.java`、`AdAuditLogMapper.java`、`AdAuditLog.java`
- Test: `AuditFlowTest`（`@Tag("db")`）

**Interfaces:**
- Consumes: `AdStatus.canTransitionTo`、`advertiser_ad`、`ad_audit_log`。
- Produces: `POST /openapi/ad/audit` ← `{adId, pass, reason}` → `ApiResult<{adId, status, auditAt}>`

- [ ] **Step 1: 写失败测试**

```java
@Test void audit_通过_状态ONLINE并写审核日志() {}
@Test void audit_驳回无理由_返回40001() {}
@Test void audit_重复审核_返回40901() {}
@Test void audit_驳回后修改重投_允许再次AUDITING() {}   // REJECTED -> AUDITING
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: FAIL

- [ ] **Step 2: 实现审核**

通过：`AUDITING→ONLINE` 并写 `audit_by/audit_at`；驳回：`AUDITING→REJECTED` + `reject_reason`；每次都写 `ad_audit_log`。

- [ ] **Step 3: 实现重投接口**（复用 API-06，`adId` 存在时走更新分支：仅 `REJECTED/OFFLINE` 可重投，且必须改动 `creativeUrl|target|bidPrice|budgetTotal` 之一，否则 40901）

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-platform
git commit -m "feat: 广告审核与驳回重投"
```

---

### Task 11: 电商站广告创建入口与效果看板

**Files:**
- Create: `ad-mall/.../ad/AdController.java`、`AdService.java`、`PlatformAdClient.java`、`AdRefMapper.java`、`AdRef.java`
- Create: `ad-mall/.../stat/StatController.java`、`PlatformStatClient.java`
- Test: `MallAdFlowTest`（平台调用用 `MockRestServiceServer`）

**Interfaces:**
- Consumes: 平台 API-06/08/11（任务 9、10、18）。
- Produces:
  - `POST /api/mall/ad` ← 商家表单 → `ApiResult<{platformAdId, status}>`（内部调 API-06 并写 `ad_ref`）
  - `GET /api/mall/ad` → 本地 `ad_ref` + 平台状态（平台失败时返回缓存状态并标记 `stale=true`）
  - `GET /api/mall/ad/{id}/stat?from&to` → 透传平台 API-11

- [ ] **Step 1: 写失败测试**

```java
@Test void createAd_透传平台并写ad_ref() {}
@Test void createAd_平台报40002_原样返回() {}
@Test void listAd_平台不可达_返回缓存并标记stale() {}
@Test void stat_非本人广告_返回40301() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-mall -am test`
Expected: FAIL

- [ ] **Step 2: 实现投放入口**（表单校验镜像平台规则：预算 ≥10、URL scheme、定向非空）

- [ ] **Step 3: 实现列表与看板**（状态同步用 60s 缓存）

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-mall -am test`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-mall
git commit -m "feat: 电商站广告创建入口与效果看板"
```

---

### Task 12: 平台广告检索（核心：召回 + 打分 + TopN + 兜底）

**Files:**
- Create: `ad-platform/.../match/AdServeController.java`、`MatchService.java`（纯排序逻辑）、`RecallService.java`（DB 过滤）、`AdCandidate.java`、`InterestTag.java`、`ScoredAd.java`、`FallbackService.java`
- Create: `ad-platform/.../match/AdRequestLog.java`、`AdRequestLogMapper.java`
- Create: `ad-common/.../dto/AdServeItem.java`
- Test: `MatchServiceTest`（纯单测，覆盖全部打分/过滤规则）、`AdServeApiTest`（`@Tag("db")`）

**Interfaces:**
- Consumes: `InterestService.tagsOf(uid)`（任务 8）、`advertiser_ad`/`ad_slot`/`ad_request_log`。
- Produces:
  - `GET /openapi/ad/serve?slotCode&siteCode&uid&ts&nonce`（签名走拦截器）→ `ApiResult<{requestId, fallback, ads[AdServeItem]}>`
  - `MatchService.rank(List<AdCandidate> candidates, List<InterestTag> tags, int topN) -> List<ScoredAd>`，`ScoredAd{adId, score, matchReasons}`，公式见方案 §4.4.3
  - `RecallService.recall(String slotCode, String uid, LocalDateTime now) -> List<AdCandidate>`

- [ ] **Step 1: 写失败测试（纯函数，先不碰库）**

```java
@Test void rank_类目命中权重高_排第一() {}
@Test void rank_无定向广告_得基础分0_3() {}
@Test void rank_出价相同时_CTR高者优先() {}
@Test void recall_排除非ONLINE广告() {}
@Test void recall_排除排期未开始与已结束() {}          // Review Focus #4
@Test void recall_排除预算为0() {}
@Test void recall_地域不命中则排除() {}
@Test void recall_时段不命中则排除() {}
@Test void serve_返回按score降序且不超过TopN() {}
@Test void serve_无匹配_返回兜底且code0() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dtest=MatchServiceTest`
Expected: FAIL

- [ ] **Step 2: 实现 `MatchService.rank`（纯函数）**

`score = 100*(0.6*match + 0.2*bidNorm + 0.2*ctrNorm)`；`match` 类目命中取最高类目权重归一值，关键词命中取最高关键词权重×0.8 归一值，无定向=0.3；`ctrNorm=(clicks+1)/(impressions+100)`；`bidNorm=bid/maxBid`（同批候选内归一，`maxBid=0` 时该分项取 0）。

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dtest=MatchServiceTest`
Expected: PASS

- [ ] **Step 3: 实现召回与接口**

召回 SQL：`status='ONLINE' AND schedule_start<=now AND schedule_end>=now AND budget_remaining>0`；地域/时段在内存按 `AdTarget` 过滤（`regions` 为空视为通配）；写 `ad_request_log`（`candidate_cnt/returned_ids/cost_ms`）；命中不足时追加兜底（`fallback=true`，不计费标记 `is_fallback`）。

- [ ] **Step 4: 运行接口测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-platform ad-common
git commit -m "feat: 广告定向召回与加权排序（精准投放核心）"
```

---

### Task 13: 新闻站接入层与广告位渲染

**Files:**
- Create: `ad-media-news/.../ad/AdClient.java`（`RestClient`，连接 1s/读 2s）、`SlotController.java`、`SlotService.java`（30s 缓存 + 降级）、`AdFallback.java`
- Create: `ad-media-news/.../ad/AdServeResponse.java`（`record AdServeResponse(String requestId, boolean fallback, List<AdServeItem> ads)`）、`AdServeItemView.java`（`{adId,title,imgUrl,clickUrl}`）
- Create: `ad-media-news/.../article/ArticleController.java`、`ArticleMapper.java`
- Create: `ad-media-news/.../auth/ReaderAuthController.java`（登录 + 调 API-01 换 UID）
- Test: `SlotServiceTest`（`MockRestServiceServer`）、`NewsApiTest`

**Interfaces:**
- Consumes: 平台 API-09（任务 12）、API-01（任务 4）；`news_article`/`reader`/`slot_page`。
- Produces:
  - `GET /api/slot/{slotCode}/ads?uid=` → `ApiResult<{fallback, ads[{adId,title,imgUrl,clickUrl}]}>`（**任何异常都返回 code=0 + 占位广告**）
  - `GET /api/news/list`、`GET /api/news/{id}`
  - `AdClient.serve(String slotCode, String uid, long ts, String nonce, String sign) -> AdServeResponse`（反序列化平台 §4.4.3 响应体；媒体侧不透传 `score/matchReasons`、不透传平台地址与密钥）

- [ ] **Step 1: 写失败测试**

```java
@Test void slotAds_正常_带签名请求平台并返回广告() {}
@Test void slotAds_平台不可达_返回兜底且200() {}          // Review Focus #2
@Test void slotAds_uid缺失_返回空列表且200() {}            // Review Focus #1
@Test void slotAds_平台返回50301_透传fallback() {}
@Test void articleList_返回种子12篇中的第一页() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-media-news -am test`
Expected: FAIL

- [ ] **Step 2: 实现 `AdClient` 与签名**

用 `SignUtil.sign(NEWS_SECRET, "news", uid, ts, nonce)`；`uid` 为空时仍可调用（平台按无兴趣处理），但媒体站自身不报错。

- [ ] **Step 3: 实现 `SlotService` 降级与缓存**

捕获 `ResourceAccessException`/超时/非 0 业务码 → 返回本地占位广告（`fallback=true`）；缓存 key `uid+slotCode`，TTL 30s，容量 1000（Caffeine 或手写 LRU）。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-media-news -am test`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-media-news
git commit -m "feat: 新闻站广告位接入与降级兜底"
```

---

### Task 14: 短视频站视频流与贴片广告

**Files:**
- Create: `ad-media-video/.../feed/VideoController.java`、`VideoMapper.java`
- Create: `ad-media-video/.../ad/AdClient.java`、`SlotController.java`、`SlotService.java`（复用任务 13 结构，独立实现）
- Create: `ad-media-video/.../auth/ViewerAuthController.java`
- Test: `VideoApiTest`

**Interfaces:**
- Consumes: API-01/09；`video`/`viewer`/`slot_page`。
- Produces: `GET /api/video/feed?page&size` → `ApiResult<{records[video], ads:[]}>`（每条视频附带 `preroll: AdServeItem|null`）；`GET /api/slot/{slotCode}/ads?uid=`（同任务 13 契约）

- [ ] **Step 1: 写失败测试**

```java
@Test void feed_返回10条视频() {}
@Test void feed_每条带preroll字段且可为空() {}
@Test void slot_preroll_返回广告时带skipAfter5() {}
@Test void slot_平台不可达_返回空广告且feed正常() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-media-video -am test`
Expected: FAIL

- [ ] **Step 2: 实现 feed 与贴片**

一次 feed 请求只做 1~2 次广告请求（按条插广告会放大 QPS）；`skipAfter` 固定 5 秒返回给前端。

- [ ] **Step 3: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-media-video -am test`
Expected: PASS

- [ ] **Step 4: Commit**

```bash
git add ad-media-video
git commit -m "feat: 短视频站视频流与贴片广告接入"
```

---

### Task 15: 平台事件接入与计费（API-10 上半）

**Files:**
- Create: `ad-platform/.../billing/EventController.java`、`EventService.java`、`AdEventMapper.java`、`AdEvent.java`
- Create: `ad-platform/.../billing/BillingCalculator.java`（纯函数）、`FrequencyGuard.java`
- Create: `ad-common/.../dto/AdEventBatchRequest.java`、`AdEventItem.java`
- Test: `BillingCalculatorTest`（纯单测）、`EventIngestTest`（`@Tag("db")`）

**Interfaces:**
- Consumes: `advertiser_ad.billing_type/bid_price`、`ad_event` 唯一键。
- Produces:
  - `POST /openapi/ad/event/batch` ← `{siteCode, events[≤50]}` → `ApiResult<{accepted, duplicated, rejected, totalCost}>`
  - `BillingCalculator.cost(BillingType type, BigDecimal bid) -> BigDecimal`（CPM=`bid/1000`，CPC=`bid`；`setScale(4, HALF_UP)`）
  - `FrequencyGuard.allow(String uid, long adId, EventType type, String sessionId) -> boolean`（同会话同广告同类型 1 次）

- [ ] **Step 1: 写失败测试**

```java
@Test void cost_CPM出价12_5_单次曝光0_0125() {}
@Test void cost_CPC出价3_单次点击3() {}
@Test void cost_CPM的点击_返回0() {}                     // 只计数不扣费
@Test void ingest_重复eventId_只计费一次() {}
@Test void ingest_并发同eventId_不抛异常且只计费一次() {}   // Review Focus #3
@Test void ingest_超过50条_返回40001() {}
@Test void ingest_超频_拒计费但accepted() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: FAIL

- [ ] **Step 2: 实现计费计算器（纯函数）**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dtest=BillingCalculatorTest`
Expected: PASS

- [ ] **Step 3: 实现事件接入**

先按 `event_id` 查重（快路径），再 `INSERT`，捕获 `DuplicateKeyException` 归入 `duplicated`；`occurred_at` 与服务器时间偏差 >10 分钟的事件 `rejected`。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-platform ad-common
git commit -m "feat: 广告事件接入、幂等与CPM/CPC计费"
```

---

### Task 16: 预算原子扣减、自动下线与预算流水

**Files:**
- Create: `ad-platform/.../billing/BudgetService.java`、`BudgetLedgerMapper.java`、`BudgetLedger.java`、`AdStateService.java`
- Modify: `ad-platform/.../billing/EventService.java`（接入扣减）
- Test: `BudgetConcurrencyTest`（`@Tag("db")`）

**Interfaces:**
- Consumes: `advertiser_ad.budget_remaining/version`、`budget_ledger`。
- Produces:
  - `BudgetService.deduct(long adId, BigDecimal cost) -> boolean`（`UPDATE advertiser_ad SET budget_remaining=budget_remaining-? WHERE id=? AND budget_remaining>=?`，影响行数 0 返回 false）
  - `AdStateService.markExhausted(long adId)`、`markExpired(long adId)`（幂等）
  - 流水记录 `budget_ledger{ad_id, biz_type, amount, balance_after, ref_event_id}`

- [ ] **Step 1: 写失败测试**

```java
@Test void deduct_余额充足_扣减并返回true() {}
@Test void deduct_余额不足_返回false且余额不变() {}
@Test void deduct_100并发扣减_余额不为负() {}
@Test void deduct_千次一分_无精度丢失() {}                // 0.0001 × 1000 = 0.1
@Test void deduct_余额扣到0_广告转EXHAUSTED() {}
@Test void markExpired_重复调用_幂等() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dtest=BudgetConcurrencyTest -Dgroups=db`
Expected: FAIL

- [ ] **Step 2: 实现原子扣减**

单条 SQL 完成判断与扣减，不加分布式锁；扣减成功写 `budget_ledger`（同事务）；事务隔离级别保持默认 `REPEATABLE_READ`。

- [ ] **Step 3: 实现状态流转**

余额 ≤0 → `ONLINE→EXHAUSTED`；定时任务（每分钟）把 `schedule_end < now` 的 `ONLINE` 广告置 `EXPIRED`。

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dtest=BudgetConcurrencyTest -Dgroups=db`
Expected: PASS（含 100 线程用例）

- [ ] **Step 5: Commit**

```bash
git add ad-platform
git commit -m "feat: 预算原子扣减、流水与广告自动下线"
```

---

### Task 17: 媒体站曝光/点击上报与点击中转

**Files:**
- Create: `ad-media-news/.../event/EventController.java`、`EventService.java`、`LocalEventMapper.java`、`LocalEvent.java`、`ClickController.java`
- Create: `ad-media-news/.../revenue/RevenueController.java`、`PlatformSettlementClient.java`（调 API-12）
- Create: `ad-media-video/.../event/`、`ad-media-video/.../revenue/`（同构，独立实现）
- Test: `ClickRedirectTest`、`EventReportTest`、`RevenueTest`

**Interfaces:**
- Consumes: 平台 API-10（任务 15）、API-12（任务 18）。
- Produces:
  - `GET /ad/click?ad=&req=&target=` → `302 Location: target`（先上报 CLICK，再跳转；上报失败仍跳转）
  - `POST /api/event/impression` ← `{adId, requestId, eventId, occurredAt}` → `ApiResult<{synced}>`
  - `GET /api/publisher/revenue?from&to` → `ApiResult<{total, records[{statDate,impressions,clicks,revenue}]}>`（透传 API-12，按本站 `siteCode` 过滤；平台不可达返回缓存 + `stale=true`）
  - `EventService.enqueue(LocalEvent e)`：本地 `event_local` 落库（`synced=0`），批量（≤50）刷给平台

- [ ] **Step 1: 写失败测试**

```java
@Test void click_上报成功_302到落地页() {}
@Test void click_平台不可达_仍302跳转() {}
@Test void click_target为空_302到站点首页() {}
@Test void impression_批量上报成功_本地synced置1() {}
@Test void impression_上报失败_保留synced0待重试() {}
@Test void revenue_透传平台日结且按本站过滤() {}
@Test void revenue_平台不可达_返回缓存并标记stale() {}
```

Run: `.\scripts\mvn21.cmd -q -pl ad-media-news -am test`
Expected: FAIL

- [ ] **Step 2: 实现点击中转（先计费后跳转，异常不阻塞跳转）**

- [ ] **Step 3: 实现曝光批量上报**（攒批 500ms 或 50 条，二选一先到；`eventId` 由媒体站生成 UUID）

- [ ] **Step 4: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-media-news -am test`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add ad-media-news ad-media-video
git commit -m "feat: 媒体站曝光点击上报与点击中转"
```

---

### Task 18: 日结与统计报表（API-11/12）

**Files:**
- Create: `ad-platform/.../report/StatController.java`、`StatService.java`、`AdStatDailyMapper.java`、`SettlementDailyMapper.java`
- Create: `ad-platform/.../report/SettlementJob.java`（`@Scheduled(cron="0 5 0 * * ?")`）
- Test: `ReportApiTest`（`@Tag("db")`）

**Interfaces:**
- Consumes: `ad_event`、`ad_stat_daily`、`settlement_daily`、`media_site`。
- Produces:
  - `GET /openapi/ad/{adId}/stat?from&to&granularity` → `ApiResult<{summary, daily[]}>`
  - `GET /openapi/settlement/daily?siteCode&from&to` → `ApiResult<{total, records[]}>`
  - `SettlementJob.runFor(LocalDate date)`：聚合 `ad_event` → `ad_stat_daily` + `settlement_daily`（幂等，重跑不重复累加）

- [ ] **Step 1: 写失败测试**

```java
@Test void stat_按日聚合_金额与事件合计一致() {}
@Test void stat_缺失日期_补0() {}
@Test void settlement_按媒体站点汇总() {}
@Test void settlement_重跑同一天_不重复累加() {}
@Test void stat_事件在23_59_59_归当天() {}            // Review Focus #4
```

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: FAIL

- [ ] **Step 2: 实现聚合查询与日结**

按 `occurred_at` 的日期分桶（不是 `created_at`）；`settlement_daily` 以 `(media_site_id, stat_date)` 唯一键 `REPLACE`/`ON DUPLICATE KEY UPDATE` 实现重跑幂等；金额 `SUM(cost)` 保持 4 位。

- [ ] **Step 3: 运行测试**

Run: `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dgroups=db`
Expected: PASS

- [ ] **Step 4: Commit**

```bash
git add ad-platform
git commit -m "feat: 广告统计与媒体日结单"
```

---

### Task 19: 前端脚手架（4 个 Vue 应用）

**Files:**
- Create: `web/mall-web/`、`web/platform-web/`、`web/news-web/`、`web/video-web/`（Vite + Vue3 + Element Plus + Vue Router + Axios + Vitest）
- Create: 每个应用 `src/api/request.ts`（统一响应体解包、401 跳登录、错误提示）、`src/api/sign.ts`（前端不签名，仅透传 uid 参数）、`.env.development`（后端地址）
- Test: `src/api/__tests__/request.spec.ts`

**Interfaces:**
- Consumes: 各后端 baseURL（`VITE_API_BASE`）。
- Produces:
  - `request.get<T>(url, params): Promise<T>`（`code!==0` 抛 `BizError(code,msg)`）
  - `useAuth()` 组合式函数（token 存取、角色判断）
  - 4 个可 `npm run build` 的工程

- [ ] **Step 1: 写失败测试**

```ts
it('request_业务码非0_抛出BizError', async () => { /* mock axios 返回 code=40001 */ })
it('request_401_清除token并跳转登录', async () => { })
```

Run: `npm --prefix web/mall-web run test:unit`
Expected: FAIL（`request` 未实现）

- [ ] **Step 2: 实现 `request.ts` 与 `useAuth`**

- [ ] **Step 3: 复制同一脚手架到其余 3 个应用并改标题/端口**

- [ ] **Step 4: 四个应用构建验证**

Run: `npm --prefix web/mall-web run build; npm --prefix web/platform-web run build; npm --prefix web/news-web run build; npm --prefix web/video-web run build`
Expected: 四次均 `built in ...`，无 TypeScript 错误

- [ ] **Step 5: Commit**

```bash
git add web
git commit -m "feat: 四个Vue应用脚手架与统一请求封装"
```

---

### Task 20: 平台管理端前端（会员 / 审核 / 兴趣档案）

**Files:**
- Create: `web/platform-web/src/views/LoginView.vue`、`MemberView.vue`、`AuditView.vue`、`InterestView.vue`、`AdView.vue`
- Create: `web/platform-web/src/router/index.ts`（路由守卫：无 token → 登录）
- Test: `src/views/__tests__/AuditView.spec.ts`（通过/驳回按钮调用正确接口与参数）

**Interfaces:**
- Consumes: `/api/auth/login`、`/openapi/member/page`、`/openapi/ad/audit`、`/openapi/interest/{uid}`。
- Produces: 5 个可用页面；驳回弹窗**强制填写理由**（前端校验 + 后端 40001 双保险）。

- [ ] **Step 1: 写失败测试**

```ts
it('audit_驳回未填理由_不发送请求并提示', async () => { })
it('audit_通过_调用audit接口且pass为true', async () => { })
```

Run: `npm --prefix web/platform-web run test:unit`
Expected: FAIL

- [ ] **Step 2: 实现登录页与路由守卫**

- [ ] **Step 3: 实现审核页（待审列表 + 详情抽屉 + 通过/驳回）**

- [ ] **Step 4: 实现会员页与兴趣档案页（按 uid 查询标签表，可增删改）**

Run: `npm --prefix web/platform-web run test:unit; npm --prefix web/platform-web run build`
Expected: PASS + 构建成功

- [ ] **Step 5: Commit**

```bash
git add web/platform-web
git commit -m "feat: 平台管理端会员审核与兴趣档案界面"
```

---

### Task 21: 电商站前端（商品 / 发布广告 / 看板）

**Files:**
- Create: `web/mall-web/src/views/LoginView.vue`、`ProductListView.vue`、`ProductEditView.vue`、`ProductDetailView.vue`、`AdCreateView.vue`、`AdStatView.vue`
- Test: `src/views/__tests__/AdCreateView.spec.ts`

**Interfaces:**
- Consumes: `/api/mall/login`、`/api/mall/product*`、`/api/mall/ad`、`/api/mall/ad/{id}/stat`。
- Produces: 商品详情页打开即触发埋点（前端只发请求，后端采集）；发布广告表单与平台校验一致。

- [ ] **Step 1: 写失败测试**

```ts
it('adCreate_预算低于10_前端拦截并提示', async () => { })
it('adCreate_提交成功_跳转广告列表', async () => { })
```

Run: `npm --prefix web/mall-web run test:unit`
Expected: FAIL

- [ ] **Step 2: 实现登录与商品页（列表/编辑/详情）**

- [ ] **Step 3: 实现发布广告页与效果看板（ECharts 趋势）**

- [ ] **Step 4: 运行测试与构建**

Run: `npm --prefix web/mall-web run test:unit; npm --prefix web/mall-web run build`
Expected: PASS + 构建成功

- [ ] **Step 5: Commit**

```bash
git add web/mall-web
git commit -m "feat: 电商站商品、发布广告与效果看板界面"
```

---

### Task 22: 媒体两站前端（广告位渲染 / 曝光上报 / 超时占位）

**Files:**
- Create: `web/news-web/src/composables/useAdSlot.ts`、`web/video-web/src/composables/useAdSlot.ts`
- Create: `web/news-web/src/views/HomeView.vue`、`ArticleView.vue`、`RevenueView.vue`
- Create: `web/video-web/src/views/FeedView.vue`、`RevenueView.vue`
- Test: `useAdSlot.spec.ts`（两站各一份）

**Interfaces:**
- Consumes: `/api/slot/{slotCode}/ads`、`/api/news/list`、`/api/video/feed`、`/api/publisher/revenue`。
- Produces: `useAdSlot(slotCode)` 返回 `{ads, loading, fallback, load()}`
  - 无 `uid` → **不发请求**，直接 `fallback=true` 显示占位（Review Focus #1）
  - 3s 超时 → `fallback=true`，页面不阻塞（Review Focus #2）
  - 渲染成功（`IntersectionObserver` 可见）→ 调 `/api/event/impression` 上报

- [ ] **Step 1: 写失败测试**

```ts
it('load_无uid_不发请求且fallback为true', async () => { })
it('load_请求超时3s_降级为fallback且不抛错', async () => { })
it('render_元素可见后_调用曝光上报一次', async () => { })
```

Run: `npm --prefix web/news-web run test:unit`
Expected: FAIL

- [ ] **Step 2: 实现 `useAdSlot`**（AbortController 3s；`visibility` 用 IntersectionObserver；上报失败静默）

- [ ] **Step 3: 实现新闻站首页/详情（横幅 + 侧边栏）与收益页**

- [ ] **Step 4: 实现短视频站 Feed（贴片 5s 可跳过）与收益页；两站构建**

Run: `npm --prefix web/news-web run test:unit; npm --prefix web/video-web run test:unit; npm --prefix web/news-web run build; npm --prefix web/video-web run build`
Expected: PASS + 构建成功

- [ ] **Step 5: Commit**

```bash
git add web/news-web web/video-web
git commit -m "feat: 媒体两站广告位渲染、曝光上报与超时降级"
```

---

### Task 23: 部署与端到端验收（SC-01～SC-10）

**Files:**
- Create: `scripts/start-all.ps1`（用 `jdk-21\bin\java.exe` 直接启动 4 个 jar，日志到 `logs/`）、`scripts/stop-all.ps1`
- Create: `scripts/seed-demo.ps1`（生成 7 天历史行为与事件，供报表演示）
- Create: `scripts/e2e.ps1`（逐条执行 SC-01～SC-10，失败 `exit 1` 并打印第几步）
- Create: `scripts/check-isolation.ps1`（全仓搜索 `ad_platform.`/`ad_mall.`/`ad_news.`/`ad_video.` 与 `spring.datasource.url` 数量，断言 0 命中且每应用 1 个数据源）
- Create: `scripts/bench.ps1`（`ForEach-Object -Parallel` 并发 200 请求打 `ad/serve`，统计 P95 与错误率）
- Create: `docs/部署手册.md`（云服务器：JDK21、MySQL、4 个 jar + systemd/nssm、开放端口）

**Interfaces:**
- Consumes: 全部应用与脚本。
- Produces: 一键启动/停止；可重复的端到端验收。

- [ ] **Step 1: 写 `e2e.ps1`（先写断言，预期失败）**

覆盖：注册会员→商品上架→提交广告→审核通过→消费者浏览→新闻站取广告命中耳机类→点击 302→平台事件与扣费→短视频站贴片→预算耗尽自动下线→伪造签名 40103→停平台后新闻站仍 200。

Run: `.\scripts\e2e.ps1`
Expected: FAIL（应用未启动）

- [ ] **Step 2: 写 `start-all.ps1` / `stop-all.ps1`**

`.\scripts\mvn21.cmd -q -DskipTests package` → 用 `& 'C:\Program Files\Java\jdk-21\bin\java.exe' -jar` 启动四个 jar（`-Xmx256m`，不依赖 `JAVA_HOME`），等待 `/actuator/health` 全部 UP（最多 60s）。

- [ ] **Step 3: 全链路跑通**

Run: `.\scripts\init-db.ps1; .\scripts\start-all.ps1; .\scripts\e2e.ps1`
Expected: 每一步打印 `PASS`，最后 `SC-01..SC-10 ALL PASS`

- [ ] **Step 4: 写部署手册并复跑一次干净验收**

Run: `.\scripts\stop-all.ps1; .\scripts\start-all.ps1; .\scripts\e2e.ps1`
Expected: 再次全绿（验证可重复）

- [ ] **Step 5: 数据隔离断言（NFR-07 / 方案 §5.5）**

Run: `.\scripts\check-isolation.ps1`
Expected: 输出 `cross-db-refs=0`、`datasource-per-app=[1,1,1,1]`、`media-imports-platform=0`，且退出码 0

- [ ] **Step 6: 性能抽检（NFR-01）**

Run: `.\scripts\bench.ps1 -Requests 200 -Concurrency 20`
Expected: `P95 <= 200ms` 且 `errorRate <= 0.001`（不达标则先查索引：`advertiser_ad(status,schedule_start,schedule_end)`、`user_interest(uid,weight)`）

- [ ] **Step 7: Commit**

```bash
git add scripts docs
git commit -m "feat: 一键部署脚本、数据隔离断言与端到端验收"
```

---

## 计划的验收命令总表

| 目的 | 命令 | 说明 |
|---|---|---|
| 确认 JDK 版本 | `.\scripts\mvn21.cmd -v` | 输出必须是 `Java version: 21.*`，不是 26 |
| 全量单测 | `.\scripts\mvn21.cmd -q test` | 不连库，任何机器可跑 |
| 全量含 DB 测试 | `.\scripts\mvn21.cmd -q test -Dgroups=db` | 需 `.env` 配好 MySQL |
| 单模块测试 | `.\scripts\mvn21.cmd -q -pl ad-platform -am test` | `-am` 会连带编译 `ad-common` |
| 单测单个类 | `.\scripts\mvn21.cmd -q -pl ad-platform -am test -Dtest=MatchServiceTest` | 调公式时最常用 |
| 打包 | `.\scripts\mvn21.cmd -q -DskipTests package` | 产出 4 个可执行 jar |
| 建库 | `.\scripts\init-db.ps1` | 幂等，可重复执行 |
| 库校验 | `.\scripts\verify-db.ps1` | 断言种子数据条数 |
| 数据隔离断言 | `.\scripts\check-isolation.ps1` | 必须 `cross-db-refs=0` |
| 启动全部 | `.\scripts\start-all.ps1` | 内部用 `jdk-21\bin\java.exe` 起 jar |
| 端到端 | `.\scripts\e2e.ps1` | SC-01～SC-10 |
| 性能抽检 | `.\scripts\bench.ps1 -Requests 200 -Concurrency 20` | P95 ≤ 200ms |
| 前端单测 | `npm --prefix web/<app> run test:unit` | app ∈ mall/platform/news/video |
| 前端构建 | `npm --prefix web/<app> run build` | 4 个都要绿 |

> **不要直接敲 `mvn`**：那样会用 `JAVA_HOME` 里的 JDK 26，Spring Boot 3.3 与测试框架会在类版本/字节码增强阶段报错。所有 Maven 调用统一走 `scripts\mvn21.cmd`（PS7 或 `-ExecutionPolicy Bypass` 环境可用同内容的 `scripts\mvn21.ps1`）。

---

## Self-Review 记录

- **Spec 覆盖**：方案 §1.5 的 FR 编号 → 任务映射完整性检查：FR-E1～E10（T6/T7/T11）、FR-P1～P16（T4/T5/T8/T9/T10/T12/T15/T16/T18）、FR-N1～N5（T13/T17/T22）、FR-V1～V5（T14/T17/T22）、FR-I1～I3（T4）、FR-B1～B4（T15/T16/T18）。方案 §4.4 的 10 个契约接口分布在 T4/T8/T9/T10/T12/T15/T18，均有对应实现任务。NFR-01 性能 → T23 Step 6（bench），NFR-07 数据隔离 → T23 Step 5（check-isolation）。
- **第一轮自审发现的 3 处缺口（已补）**：① 媒体站「广告位提供者收益看板」（FR-N5/FR-V5）原计划缺失后端接口 → 补入 T17 的 `GET /api/publisher/revenue` 与 2 条测试；② 媒体侧 `AdServeResponse` 未定义归属 → 补入 T13 Files/Interfaces；③ NFR-01/NFR-07 无验收步骤 → 补入 T23 Step 5/6。
- **Review Focus 落点**：5 条全部有测试——#1→T13/T22，#2→T13/T22，#3→T15，#4→T12/T18，#5→T9。
- **类型一致性**：`ApiResult`/`ErrorCode`（T2）被全部后续任务引用；`SignUtil.sign` 参数顺序在 T4/T7/T13/T17 一致；`MatchService.rank` 的 `AdCandidate`/`InterestTag`/`ScoredAd` 在 T12 内自洽；`BudgetService.deduct` 返回 `boolean` 与 T16 测试断言一致；`IdentityIssueResponse` 由 T4 定义、T6 消费。
- **比例**：本计划约 1220 行 / 117 个可勾选步骤，方案 1692 行；任务内只给签名、断言与关键公式，未把实现代码抄进计划。
