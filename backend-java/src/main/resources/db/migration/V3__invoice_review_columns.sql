-- ============================================
-- V3：为存量数据库补齐发票审核字段（幂等）
-- 新库由 V1 全量基线直接包含这些字段。
-- ============================================

SET @has_reject_reason = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_invoice' AND COLUMN_NAME = 'reject_reason'
);
SET @ddl = IF(@has_reject_reason = 0,
    'ALTER TABLE `t_invoice` ADD COLUMN `reject_reason` VARCHAR(500) DEFAULT NULL COMMENT ''拒绝原因'' AFTER `status`',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_reviewed_by = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_invoice' AND COLUMN_NAME = 'reviewed_by'
);
SET @ddl = IF(@has_reviewed_by = 0,
    'ALTER TABLE `t_invoice` ADD COLUMN `reviewed_by` VARCHAR(50) DEFAULT NULL COMMENT ''审核人'' AFTER `reject_reason`',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_reviewed_at = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_invoice' AND COLUMN_NAME = 'reviewed_at'
);
SET @ddl = IF(@has_reviewed_at = 0,
    'ALTER TABLE `t_invoice` ADD COLUMN `reviewed_at` DATETIME DEFAULT NULL COMMENT ''审核时间'' AFTER `reviewed_by`',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
