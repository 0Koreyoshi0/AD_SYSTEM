-- 恢复到基线状态：只清终端用户侧数据，平台账号 / 商家 / 商品 / 广告一律保留。
USE ad_platform;
DELETE FROM ad_slot_assignment;
DELETE FROM ad_request_log;
DELETE FROM user_interest;
DELETE FROM behavior_log;
DELETE FROM user_profile;
ALTER TABLE user_profile AUTO_INCREMENT = 1;

USE ad_mall;
DELETE FROM browse_log;
DELETE FROM consumer;
ALTER TABLE consumer AUTO_INCREMENT = 1;
DELETE FROM ad_ref;

USE ad_news;
DELETE FROM reader;
ALTER TABLE reader AUTO_INCREMENT = 1;

USE ad_video;
DELETE FROM reader;
ALTER TABLE reader AUTO_INCREMENT = 1;
