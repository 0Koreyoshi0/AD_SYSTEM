-- 自动投放位：广告不选投放位时由平台在媒体站请求时现场分配，
-- 核心不变式「同一条广告在同一个站点最多只占一个广告位」由唯一键 (ad_id, media_site_id) 兜底。
-- 幂等：CREATE TABLE IF NOT EXISTS，可对已有库重复执行。
-- 用法：scripts\init-db.cmd（会按顺序应用 deploy\sql 下的脚本）
USE ad_platform;

CREATE TABLE IF NOT EXISTS `ad_slot_assignment` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `ad_id`         BIGINT       NOT NULL COMMENT '广告 ID（advertiser_ad.id）',
    `media_site_id` BIGINT       NOT NULL COMMENT '媒体站 ID（media_site.id）',
    `slot_code`     VARCHAR(64)  NOT NULL COMMENT '当前占用的广告位编码（ad_slot.slot_code）',
    `source`        VARCHAR(16)  NOT NULL DEFAULT 'MATCH' COMMENT '分配来源：MATCH=定向命中，RANDOM=未登录随机，FALLBACK=可投池兜底',
    `assigned_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '分配时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ad_site` (`ad_id`, `media_site_id`),
    KEY `idx_site_slot` (`media_site_id`, `slot_code`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '广告位现场分配绑定：每条广告每个站点最多 1 个位';
