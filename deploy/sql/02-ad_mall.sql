-- 电商库：商品、类目、消费者、浏览日志、本地广告引用
USE ad_mall;

CREATE TABLE IF NOT EXISTS merchant (
  id                   BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  merchant_name        VARCHAR(64) NOT NULL,
  username             VARCHAR(64) NOT NULL,
  password_hash        VARCHAR(100) NOT NULL,
  platform_member_code VARCHAR(32)          DEFAULT NULL COMMENT '对应平台 member_code',
  platform_uid         VARCHAR(32)          DEFAULT NULL,
  status               TINYINT     NOT NULL DEFAULT 1,
  created_at           DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username)
) COMMENT '电商商家';

CREATE TABLE IF NOT EXISTS category (
  id        BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  parent_id BIGINT               DEFAULT 0,
  name      VARCHAR(64) NOT NULL,
  sort      INT         NOT NULL DEFAULT 0
) COMMENT '商品类目';

CREATE TABLE IF NOT EXISTS product (
  id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  merchant_id BIGINT        NOT NULL,
  name        VARCHAR(128)  NOT NULL,
  category_id BIGINT        NOT NULL,
  keywords    VARCHAR(512)           DEFAULT NULL,
  price       DECIMAL(12,2) NOT NULL,
  cover_url   VARCHAR(512)           DEFAULT NULL,
  status      TINYINT       NOT NULL DEFAULT 1 COMMENT '1上架 0下架',
  created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_merchant (merchant_id),
  KEY idx_category (category_id)
) COMMENT '商品';

CREATE TABLE IF NOT EXISTS consumer (
  id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(64)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  nickname      VARCHAR(64)           DEFAULT NULL,
  platform_uid  VARCHAR(32)           DEFAULT NULL COMMENT '登录后由平台签发',
  status        TINYINT      NOT NULL DEFAULT 1,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username),
  KEY idx_uid (platform_uid)
) COMMENT '消费者';

CREATE TABLE IF NOT EXISTS browse_log (
  id           BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  consumer_id  BIGINT      NOT NULL,
  platform_uid VARCHAR(32)          DEFAULT NULL,
  product_id   BIGINT      NOT NULL,
  category_id  BIGINT      NOT NULL,
  keywords     VARCHAR(512)         DEFAULT NULL,
  stay_seconds INT         NOT NULL DEFAULT 0,
  reported     TINYINT     NOT NULL DEFAULT 0 COMMENT '0未上报 1已上报 2放弃',
  retry_count  INT         NOT NULL DEFAULT 0,
  last_try_at  DATETIME             DEFAULT NULL COMMENT '最后一次上报尝试时间（指数退避用）',
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_reported (reported, created_at),
  KEY idx_consumer (consumer_id, created_at)
) COMMENT '浏览行为日志（本地）';

CREATE TABLE IF NOT EXISTS ad_ref (
  id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  merchant_id    BIGINT       NOT NULL,
  platform_ad_id BIGINT       NOT NULL,
  title          VARCHAR(128) NOT NULL,
  status         VARCHAR(16)  NOT NULL,
  synced_at      DATETIME              DEFAULT NULL,
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_merchant (merchant_id),
  UNIQUE KEY uk_platform_ad (platform_ad_id)
) COMMENT '本地广告引用（看板用）';
