-- 08: 广告位绑定改为「用户 + 站点」维度，并加 TTL（需求：个性化动态投放）
--
-- 背景：旧表 UNIQUE (ad_id, media_site_id) 是「广告×站点」全局唯一且永不失效，
-- 导致 ①一个人影响所有人（全站只能有一套分配）②一次决策永久固定（画像变化不生效）。
-- 绑定属于「决策缓存」，可安全重建（部署/初始化时清空，下次请求自动重建）。
USE ad_platform;

DROP TABLE IF EXISTS ad_slot_assignment;
CREATE TABLE ad_slot_assignment (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  uid           VARCHAR(32)  NOT NULL COMMENT '用户 UID；未登录固定为 ANON',
  ad_id         BIGINT       NOT NULL,
  media_site_id BIGINT       NOT NULL,
  slot_code     VARCHAR(64)  NOT NULL,
  source        VARCHAR(16)  NOT NULL,
  assigned_at   DATETIME     NOT NULL,
  expire_at     DATETIME     NOT NULL COMMENT '过期即重新决策',
  PRIMARY KEY (id),
  UNIQUE KEY uk_uid_ad_site (uid, ad_id, media_site_id),
  KEY idx_uid_site (uid, media_site_id),
  KEY idx_expire (expire_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='广告位现场分配绑定（按用户，带 TTL）';