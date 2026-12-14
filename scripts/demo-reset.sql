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
DELETE FROM advertiser_ad;
DELETE FROM behavior_log;
DELETE FROM user_interest;
DELETE FROM user_profile;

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
