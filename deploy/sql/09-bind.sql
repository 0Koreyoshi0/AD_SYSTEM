-- v1.2：媒体站账号绑定电商账号。
-- bound_uid：媒体站账号绑定的电商全局 UID；NULL 表示未绑定。
-- 未绑定时广告位走可投池（自己 uid）；绑定后投放用电商 UID，个人化推荐随之生效。
-- 幂等：列已存在时跳过（MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断）。

USE ad_news;
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA = 'ad_news' AND TABLE_NAME = 'reader' AND COLUMN_NAME = 'bound_uid');
SET @ddl := IF(@col = 0,
    'ALTER TABLE ad_news.reader ADD COLUMN bound_uid VARCHAR(32) DEFAULT NULL COMMENT ''绑定的电商全局 UID，NULL=未绑定''',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

USE ad_video;
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA = 'ad_video' AND TABLE_NAME = 'reader' AND COLUMN_NAME = 'bound_uid');
SET @ddl := IF(@col = 0,
    'ALTER TABLE ad_video.reader ADD COLUMN bound_uid VARCHAR(32) DEFAULT NULL COMMENT ''绑定的电商全局 UID，NULL=未绑定''',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
