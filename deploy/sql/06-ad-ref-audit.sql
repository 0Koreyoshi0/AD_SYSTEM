-- v1.1 方案A：电商站「我的广告」需要展示审核结果并支持重投，故 ad_ref 补两列镜像。
-- 幂等：重复执行不报错；脚本自带 USE，避免 ERROR 1046 No database selected。
USE ad_mall;

DROP PROCEDURE IF EXISTS adput_add_column_ad_ref;

DELIMITER $$
CREATE PROCEDURE adput_add_column_ad_ref(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_ddl VARCHAR(255))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = DATABASE() AND table_name = p_table AND column_name = p_column) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_ddl);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL adput_add_column_ad_ref('ad_ref', 'reject_reason', 'VARCHAR(255) NULL COMMENT ''审核驳回理由（平台镜像）''');
CALL adput_add_column_ad_ref('ad_ref', 'audit_at', 'DATETIME NULL COMMENT ''最近审核时间（平台镜像）''');

DROP PROCEDURE IF EXISTS adput_add_column_ad_ref;
