-- 演示数据重置（仅本机开发库；只删演示/测试残留，保留 4 个正式会员与账号）
-- 用法：scripts\reset-demo-data.cmd
USE ad_platform;

DELETE FROM ad_event;
DELETE FROM ad_request_log;
DELETE FROM ad_stat_daily;
DELETE FROM ad_audit_log;
DELETE FROM budget_ledger;
DELETE FROM settlement_daily;
DELETE FROM api_nonce;
DELETE FROM ad_slot_assignment;
DELETE FROM advertiser_ad;
DELETE FROM behavior_log;
DELETE FROM user_interest;
DELETE FROM user_profile;

-- 重新写入演示用户档案与初始兴趣（与 90-seed 一致）：行为上报要求 UID 已在档案里
INSERT INTO user_profile (id, uid, nickname, source_site) VALUES
(1, 'U100001', '数码控小林', 'mall'),
(2, 'U100002', '爱逛街的阿May', 'mall'),
(3, 'U100003', '财经读者老王', 'news');
INSERT INTO user_interest (id, uid, tag_type, tag_value, weight, last_active_at) VALUES
(1, 'U100001', 'CATEGORY', '数码',   45.0000, NOW()),
(2, 'U100001', 'CATEGORY', '手机',   40.0000, NOW()),
(3, 'U100001', 'KEYWORD',  '旗舰机', 40.0000, NOW()),
(4, 'U100002', 'CATEGORY', '服饰',   45.0000, NOW()),
(5, 'U100002', 'KEYWORD',  '连衣裙', 40.0000, NOW()),
(6, 'U100003', 'CATEGORY', '财经',   45.0000, NOW());

-- 集成测试遗留：每跑一次 e2e 就会多一个 itXXXXX 站点/会员，测试还会直接插广告
DELETE FROM media_site WHERE id > 3;
DELETE FROM member WHERE id > 4;
DELETE FROM sys_user WHERE id > 4;

DELETE FROM ad_slot WHERE slot_code LIKE 'news_dup_%' OR slot_code LIKE 'news_test_%';

ALTER TABLE advertiser_ad AUTO_INCREMENT = 1;
ALTER TABLE ad_event AUTO_INCREMENT = 1;
ALTER TABLE ad_audit_log AUTO_INCREMENT = 1;

USE ad_mall;

DELETE FROM ad_ref;
DELETE FROM browse_log;
DELETE FROM merchant WHERE username <> 'malladmin';
ALTER TABLE ad_ref AUTO_INCREMENT = 1;

USE ad_news;
DELETE FROM event_local;

USE ad_video;
DELETE FROM event_local;
