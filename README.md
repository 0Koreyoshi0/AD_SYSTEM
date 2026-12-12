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
        N3 --- N4[收益看板]
    end
    subgraph 短视频站 ad-media-video :8083
        V1[视频流] --- V2[信息流原生/贴片]
        V2 --- V3[曝光/点击上报]
        V3 --- V4[收益看板]
    end
    M2 -- 行为上报 --> P3
    M3 -- 广告提交/审核 --> P2
    M4 -- 效果查询 --> P6
    N2 -- 取广告 --> P4
    V2 -- 取广告 --> P4
    N3 -- 事件批量 --> P5
    V3 -- 事件批量 --> P5
    N4 -- 日结单 --> P6
    V4 -- 日结单 --> P6
    M1 -. 首次登录 .-> P1
```

**数据隔离**：每个应用一个 `DataSource`，只访问自己的 schema；平台持有全局用户兴趣，媒体站只拿到素材（`adId/title/imgUrl/clickUrl`），拿不到出价与得分。

## 三、模块与端口

| 模块 | 端口 | 数据库 | 职责 |
|---|---|---|---|
| `ad-platform` | 8081 | `ad_platform` | 身份中心、会员与广告审核、兴趣画像、召回打分投放、事件计费、统计日结 |
| `ad-mall` | 8080 | `ad_mall` | 商品与类目、浏览埋点与异步重试上报、广告创建入口、效果看板 |
| `ad-media-news` | 8082 | `ad_news` | 新闻内容、广告位渲染（含降级）、曝光点击上报、收益看板 |
| `ad-media-video` | 8083 | `ad_video` | 视频流、原生广告与贴片（跳过 5s）、上报、收益看板 |
| `ad-common` | — | — | 跨站契约：统一响应体、错误码、HMAC 签名、JWT 编解码、状态机常量、DTO |

## 四、技术栈

JDK 21 · Spring Boot 3.3.0 · MyBatis-Plus 3.5.7 · MySQL 8.0 · JUnit 5 + MockMvc + JsonPath · BCrypt（`spring-security-crypto`）
Maven 使用项目内包装 `scripts/mvn21.cmd`（临时把 `JAVA_HOME` 指向 JDK 21，**不改全局环境变量**），依赖仓库放在项目内 `.m2repo/`。

## 五、快速开始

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
cmd /c scripts\mvn21.cmd -B test          # 全仓：5 个模块 137 个用例
cmd /c scripts\mvn21.cmd -B -pl ad-platform -am test   # 只跑某个模块
```

测试策略：纯函数用真单测（打分公式、计费规则、状态机、JWT/签名）；跨站调用用 JDK 内置 `HttpServer` 起桩服务 + `@DynamicPropertySource` 注入地址；降级路径用不可达地址（`http://127.0.0.1:1`）验证；数据库相关用例打 `@Tag("db")`。

## 七、主要接口

| 编号 | 接口 | 说明 |
|---|---|---|
| API-01 | `POST /openapi/identity/issue` | 站点首登换全局 UID + 跨站票据 |
| API-02 | `POST /openapi/identity/verify` | 票据校验 |
| API-05/06 | `/openapi/interest/**` | 兴趣档案查询与人工修正 |
| API-07 | `POST /openapi/ad/submit` | 广告提交/驳回重投 |
| API-08 | `POST /openapi/ad/audit` | 审核通过/驳回 |
| API-09 | `GET /openapi/ad/serve` | 投放：召回 + 打分 + TopN + 兜底 |
| API-10 | `POST /openapi/ad/event/batch` | 曝光/点击批量上报（幂等 + 计费） |
| API-11 | `GET /openapi/stat/ad/{adId}` | 广告效果（按日，缺失补 0） |
| API-12 | `GET /openapi/settlement/daily` | 媒体日结单 |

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
ad-mall/        电商站
ad-media-news/  新闻媒体站
ad-media-video/ 短视频媒体站
deploy/sql/     4 个库的 DDL 与种子数据
scripts/        初始化、校验、构建包装脚本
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
scripts\e2e.cmd              # SC-01~SC-10 端到端业务闭环，全绿输出 E2E_PASSED
scripts\check-isolation.cmd  # NFR-07 站点隔离静态自检
scripts\bench.cmd            # NFR-01 投放接口冒烟（200 请求）
scripts\stop-all.cmd         # 停服
```

实测（2026-12-12）：`E2E_PASSED (SC-01..SC-10)`、`ISOLATION_CHECK_PASSED`、
`ok=200/200 ... throughput=65.1 req/s`。部署细节、启动顺序、IDEA 配置与常见问题见本地
`docs/部署手册.md`（不纳入版本库）。