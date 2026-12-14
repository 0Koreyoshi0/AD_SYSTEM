-- v1.1 迁移：投放位置、广告位容量、请求明细计数
-- 幂等：可对已有库重复执行（先查 information_schema 再 ALTER）。
-- 用法：scripts\init-db.cmd（会按顺序应用 deploy\sql 下的脚本）

USE ad_platform;

DROP PROCEDURE IF EXISTS adput_add_column;
DELIMITER $$
CREATE PROCEDURE adput_add_column(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) THEN
        SET @adput_ddl = CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN ', ddl);
        PREPARE adput_stmt FROM @adput_ddl;
        EXECUTE adput_stmt;
        DEALLOCATE PREPARE adput_stmt;
    END IF;
END$$
DELIMITER ;

-- 投放位置（广告位白名单）：每条广告每个站点至多 1 个位，跨站可多选
CALL adput_add_column('advertiser_ad', 'slot_codes',
    '`slot_codes` JSON DEFAULT NULL COMMENT ''投放位置：广告位白名单，每站至多 1 位'' AFTER `target_json`');
CALL adput_add_column('advertiser_ad', 'placement_at',
    '`placement_at` DATETIME DEFAULT NULL COMMENT ''投放应答规则最近一次变更时间''');
CALL adput_add_column('advertiser_ad', 'placement_by',
    '`placement_by` BIGINT DEFAULT NULL COMMENT ''最近一次变更的操作账号''');

-- 广告位容量：一次请求最多展示几条（默认 1，横幅/侧边栏/贴片都是 1）
CALL adput_add_column('ad_slot', 'capacity',
    '`capacity` TINYINT NOT NULL DEFAULT 1 COMMENT ''单次请求最多展示条数'' AFTER `billing_default`');

-- 请求明细计数：广告主据此解释「为什么我的广告没有曝光」
CALL adput_add_column('ad_request_log', 'invited_cnt',
    '`invited_cnt` INT DEFAULT 0 COMMENT ''被邀请参投的候选数''');
CALL adput_add_column('ad_request_log', 'decided_cnt',
    '`decided_cnt` INT DEFAULT 0 COMMENT ''应答「投」的条数''');
CALL adput_add_column('ad_request_log', 'returned_cnt',
    '`returned_cnt` INT DEFAULT 0 COMMENT ''最终返回条数（0 表示未填充）''');
CALL adput_add_column('ad_request_log', 'reject_reason',
    '`reject_reason` VARCHAR(255) DEFAULT NULL COMMENT ''未填充原因''');

DROP PROCEDURE IF EXISTS adput_add_column;

-- 广告主列表按会员 + 状态过滤
SET @adput_has_idx = (SELECT COUNT(*) FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'advertiser_ad'
                        AND index_name = 'idx_advertiser');
SET @adput_idx_ddl = IF(@adput_has_idx = 0,
    'ALTER TABLE `advertiser_ad` ADD KEY `idx_advertiser` (`advertiser_id`, `status`)', 'DO 0');
PREPARE adput_stmt2 FROM @adput_idx_ddl;
EXECUTE adput_stmt2;
DEALLOCATE PREPARE adput_stmt2;
