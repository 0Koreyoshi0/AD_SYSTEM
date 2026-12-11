-- 短视频媒体库：与新闻站同构（读者/广告位绑定/事件对账），业务表换成 video
USE ad_video;

CREATE TABLE IF NOT EXISTS reader (
  id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(64)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  nickname      VARCHAR(64)           DEFAULT NULL,
  platform_uid  VARCHAR(32)           DEFAULT NULL,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username)
) COMMENT '观众';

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

CREATE TABLE IF NOT EXISTS video (
  id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  author     VARCHAR(64)  NOT NULL,
  caption    VARCHAR(255)          DEFAULT NULL,
  cover_url  VARCHAR(512)          DEFAULT NULL,
  video_url  VARCHAR(512) NOT NULL,
  duration   INT          NOT NULL DEFAULT 0,
  like_cnt   BIGINT       NOT NULL DEFAULT 0,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) COMMENT '短视频';
