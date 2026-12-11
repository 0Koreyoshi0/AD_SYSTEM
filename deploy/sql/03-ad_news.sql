-- 新闻媒体库：文章、读者、页面广告位绑定、本地事件对账
USE ad_news;

CREATE TABLE IF NOT EXISTS news_article (
  id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  category     VARCHAR(32)  NOT NULL COMMENT '科技/财经/生活',
  title        VARCHAR(255) NOT NULL,
  summary      VARCHAR(512)          DEFAULT NULL,
  content      MEDIUMTEXT            DEFAULT NULL,
  cover_url    VARCHAR(512)          DEFAULT NULL,
  published_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) COMMENT '新闻文章';

CREATE TABLE IF NOT EXISTS reader (
  id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(64)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  nickname      VARCHAR(64)           DEFAULT NULL,
  platform_uid  VARCHAR(32)           DEFAULT NULL,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username)
) COMMENT '读者';

CREATE TABLE IF NOT EXISTS slot_page (
  id        BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  page_type VARCHAR(32) NOT NULL,
  slot_code VARCHAR(64) NOT NULL,
  enabled   TINYINT     NOT NULL DEFAULT 1,
  UNIQUE KEY uk_page_slot (page_type, slot_code)
) COMMENT '页面-广告位绑定';

CREATE TABLE IF NOT EXISTS event_local (
  id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  event_id    VARCHAR(64) NOT NULL,
  ad_id       BIGINT      NOT NULL,
  event_type  VARCHAR(16) NOT NULL,
  occurred_at DATETIME    NOT NULL,
  synced      TINYINT     NOT NULL DEFAULT 0,
  UNIQUE KEY uk_event (event_id)
) COMMENT '本地事件对账表（不参与计费）';
