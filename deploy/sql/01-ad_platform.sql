-- 平台库：身份中心、广告主广告、兴趣档案、事件与结算
USE ad_platform;

-- 会员：电商站与媒体站均在平台登记
CREATE TABLE IF NOT EXISTS member (
  id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_code  VARCHAR(32)  NOT NULL COMMENT '会员编码，如 M_MALL_001',
  member_name  VARCHAR(64)  NOT NULL,
  member_type  VARCHAR(16)  NOT NULL COMMENT 'MERCHANT 电商会员 / MEDIA 媒体会员',
  contact      VARCHAR(64)           DEFAULT NULL,
  app_secret   VARCHAR(64)  NOT NULL COMMENT '站点调用签名密钥',
  status       TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_member_code (member_code)
) COMMENT '平台会员（电商站、媒体站）';

-- 平台账号：三种角色
CREATE TABLE IF NOT EXISTS sys_user (
  id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id     BIGINT       NOT NULL,
  username      VARCHAR(64)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt',
  display_name  VARCHAR(64)           DEFAULT NULL,
  role          VARCHAR(16)  NOT NULL COMMENT 'ADMIN / ADVERTISER / PUBLISHER',
  status        TINYINT      NOT NULL DEFAULT 1,
  last_login_at DATETIME              DEFAULT NULL,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username),
  KEY idx_member (member_id)
) COMMENT '平台账号';

-- 媒体站点（含电商站点登记）
CREATE TABLE IF NOT EXISTS media_site (
  id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id  BIGINT      NOT NULL,
  site_code  VARCHAR(32) NOT NULL COMMENT 'mall / news / video',
  site_name  VARCHAR(64) NOT NULL,
  site_url   VARCHAR(255)         DEFAULT NULL,
  status     TINYINT     NOT NULL DEFAULT 1,
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_site_code (site_code)
) COMMENT '媒体站点（含电商站点登记）';

-- 广告位
CREATE TABLE IF NOT EXISTS ad_slot (
  id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  media_site_id   BIGINT        NOT NULL,
  slot_code       VARCHAR(64)   NOT NULL COMMENT '如 news_banner / news_sidebar / video_preroll',
  slot_name       VARCHAR(64)   NOT NULL,
  page_type       VARCHAR(32)            DEFAULT NULL COMMENT 'home / detail / feed',
  form            VARCHAR(16)   NOT NULL COMMENT 'BANNER / SIDEBAR / FEED_VIDEO',
  width           INT                    DEFAULT NULL,
  height          INT                    DEFAULT NULL,
  billing_default VARCHAR(8)    NOT NULL DEFAULT 'CPM',
  capacity        TINYINT       NOT NULL DEFAULT 1 COMMENT '单次请求最多展示条数（v1.1）',
  floor_price     DECIMAL(12,4) NOT NULL DEFAULT 0 COMMENT 'v1.1 暂不启用（媒体只有启停权）',
  status          TINYINT       NOT NULL DEFAULT 1,
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_slot_code (slot_code),
  KEY idx_site (media_site_id)
) COMMENT '广告位';

-- 广告主广告
CREATE TABLE IF NOT EXISTS advertiser_ad (
  id               BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id        BIGINT        NOT NULL COMMENT '广告主所属会员',
  advertiser_id    BIGINT        NOT NULL COMMENT '平台 ADVERTISER 账号',
  title            VARCHAR(128)  NOT NULL,
  description      VARCHAR(512)           DEFAULT NULL,
  creative_type    VARCHAR(16)   NOT NULL COMMENT 'IMAGE / VIDEO',
  creative_url     VARCHAR(512)  NOT NULL,
  landing_url      VARCHAR(512)  NOT NULL,
  billing_type     VARCHAR(8)    NOT NULL COMMENT 'CPM / CPC',
  bid_price        DECIMAL(12,4) NOT NULL,
  budget_total     DECIMAL(12,4) NOT NULL,
  budget_remaining DECIMAL(12,4) NOT NULL,
  schedule_start   DATETIME      NOT NULL,
  schedule_end     DATETIME      NOT NULL,
  target_json      JSON                   DEFAULT NULL COMMENT '{categoryIds,keywords,regions,hours}',
  slot_codes       JSON                   DEFAULT NULL COMMENT '投放位置：广告位白名单，每站至多 1 位（v1.1）',
  placement_at     DATETIME               DEFAULT NULL COMMENT '投放应答规则最近一次变更时间（v1.1）',
  placement_by     BIGINT                 DEFAULT NULL COMMENT '最近一次变更的操作账号（v1.1）',
  status           VARCHAR(16)   NOT NULL DEFAULT 'DRAFT'
                   COMMENT 'DRAFT/AUDITING/REJECTED/ONLINE/OFFLINE/EXHAUSTED/EXPIRED',
  reject_reason    VARCHAR(512)           DEFAULT NULL,
  audit_by         BIGINT                 DEFAULT NULL,
  audit_at         DATETIME               DEFAULT NULL,
  impressions      BIGINT        NOT NULL DEFAULT 0,
  clicks           BIGINT        NOT NULL DEFAULT 0,
  version          INT           NOT NULL DEFAULT 0 COMMENT '乐观锁',
  created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_status_schedule (status, schedule_start, schedule_end),
  KEY idx_member (member_id),
  KEY idx_advertiser (advertiser_id, status)
) COMMENT '广告';

-- 审核日志
CREATE TABLE IF NOT EXISTS ad_audit_log (
  id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  ad_id       BIGINT       NOT NULL,
  auditor_id  BIGINT       NOT NULL,
  action      VARCHAR(16)  NOT NULL COMMENT 'PASS / REJECT',
  reason      VARCHAR(512)          DEFAULT NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_ad (ad_id)
) COMMENT '广告审核日志';

-- 全局用户
CREATE TABLE IF NOT EXISTS user_profile (
  id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  uid         VARCHAR(32) NOT NULL COMMENT '全局 UID，如 U100001',
  nickname    VARCHAR(64)          DEFAULT NULL,
  source_site   VARCHAR(32)          DEFAULT NULL COMMENT '首次来源站点',
  local_user_id VARCHAR(64)          DEFAULT NULL COMMENT '来源站点本地账号标识（跨站身份幂等映射）',
  created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_uid (uid),
  UNIQUE KEY uk_site_local (source_site, local_user_id)
) COMMENT '全局用户档案';

-- 兴趣标签
CREATE TABLE IF NOT EXISTS user_interest (
  id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  uid            VARCHAR(32)   NOT NULL,
  tag_type       VARCHAR(16)   NOT NULL COMMENT 'CATEGORY / KEYWORD / BRAND',
  tag_value      VARCHAR(128)  NOT NULL,
  weight         DECIMAL(8,4)  NOT NULL DEFAULT 0 COMMENT '0~100',
  last_active_at DATETIME      NOT NULL,
  updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_uid_tag (uid, tag_type, tag_value),
  KEY idx_uid_weight (uid, weight)
) COMMENT '用户兴趣档案（仅平台持有）';

-- 行为原始日志
CREATE TABLE IF NOT EXISTS behavior_log (
  id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  uid           VARCHAR(32) NOT NULL,
  source_site   VARCHAR(32) NOT NULL,
  item_id       VARCHAR(64)          DEFAULT NULL,
  item_name     VARCHAR(255)         DEFAULT NULL,
  category_id   VARCHAR(64)          DEFAULT NULL,
  keywords      VARCHAR(512)         DEFAULT NULL COMMENT '逗号分隔',
  stay_seconds  INT                  DEFAULT 0,
  event_time    DATETIME    NOT NULL,
  created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_uid_time (uid, event_time)
) COMMENT '行为日志';

-- 广告请求日志
CREATE TABLE IF NOT EXISTS ad_request_log (
  id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  request_id    VARCHAR(40) NOT NULL,
  slot_code     VARCHAR(64) NOT NULL,
  uid           VARCHAR(32)          DEFAULT NULL,
  candidate_cnt INT                  DEFAULT 0,
  returned_ids  VARCHAR(255)         DEFAULT NULL,
  invited_cnt   INT                  DEFAULT 0 COMMENT '被邀请参投的候选数（v1.1）',
  decided_cnt   INT                  DEFAULT 0 COMMENT '应答「投」的条数（v1.1）',
  returned_cnt  INT                  DEFAULT 0 COMMENT '最终返回条数，0 表示未填充（v1.1）',
  reject_reason VARCHAR(255)         DEFAULT NULL COMMENT '未填充原因（v1.1）',
  cost_ms       INT                  DEFAULT 0,
  created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_request (request_id),
  KEY idx_slot_time (slot_code, created_at)
) COMMENT '广告请求日志';

-- 曝光/点击事件（计费依据）
CREATE TABLE IF NOT EXISTS ad_event (
  id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  event_id    VARCHAR(64)   NOT NULL COMMENT '媒体站生成，幂等键',
  request_id  VARCHAR(40)            DEFAULT NULL,
  ad_id       BIGINT        NOT NULL,
  slot_id     BIGINT        NOT NULL,
  uid         VARCHAR(32)            DEFAULT NULL,
  event_type  VARCHAR(16)   NOT NULL COMMENT 'IMPRESSION / CLICK',
  site_code   VARCHAR(32)   NOT NULL,
  cost        DECIMAL(12,4) NOT NULL DEFAULT 0,
  occurred_at DATETIME      NOT NULL,
  created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_event (event_id),
  KEY idx_ad_time (ad_id, occurred_at),
  KEY idx_site_time (site_code, occurred_at)
) COMMENT '广告事件流水';

-- 广告日统计
CREATE TABLE IF NOT EXISTS ad_stat_daily (
  ad_id       BIGINT        NOT NULL,
  stat_date   DATE          NOT NULL,
  impressions BIGINT        NOT NULL DEFAULT 0,
  clicks      BIGINT        NOT NULL DEFAULT 0,
  cost        DECIMAL(12,4) NOT NULL DEFAULT 0,
  PRIMARY KEY (ad_id, stat_date)
) COMMENT '广告日聚合';

-- 媒体日结
CREATE TABLE IF NOT EXISTS settlement_daily (
  id            BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  media_site_id BIGINT        NOT NULL,
  stat_date     DATE          NOT NULL,
  impressions   BIGINT        NOT NULL DEFAULT 0,
  clicks        BIGINT        NOT NULL DEFAULT 0,
  revenue       DECIMAL(12,4) NOT NULL DEFAULT 0,
  status        VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / SETTLED',
  created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_site_date (media_site_id, stat_date)
) COMMENT '媒体日结单';

-- 预算流水（用于对账与审计）
CREATE TABLE IF NOT EXISTS budget_ledger (
  id            BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  ad_id         BIGINT        NOT NULL,
  biz_type      VARCHAR(16)   NOT NULL COMMENT 'EXPOSE / CLICK',
  amount        DECIMAL(12,4) NOT NULL,
  balance_after DECIMAL(12,4) NOT NULL,
  ref_event_id  VARCHAR(64)            DEFAULT NULL,
  created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_ad_time (ad_id, created_at)
) COMMENT '预算扣减流水';

-- 签名 nonce 去重（本机无 Redis，用表 + 唯一键实现 5 分钟防重放）
CREATE TABLE IF NOT EXISTS api_nonce (
  id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  site_code  VARCHAR(32) NOT NULL,
  nonce      VARCHAR(64) NOT NULL,
  ts         BIGINT      NOT NULL COMMENT '请求方时间戳（毫秒）',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_site_nonce (site_code, nonce),
  KEY idx_created (created_at)
) COMMENT '开放接口 nonce 去重表';
