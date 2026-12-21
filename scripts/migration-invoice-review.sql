-- ============================================
-- 增量迁移：发票审核流（拒绝原因 / 审核人 / 审核时间）
-- 适用于已经执行过 init-database.sql 的存量数据库
-- 执行一次即可：mysql -u root -p contract_risk_control < scripts/migration-invoice-review.sql
-- ============================================

USE `contract_risk_control`;

ALTER TABLE `t_invoice`
    ADD COLUMN `reject_reason` VARCHAR(500) DEFAULT NULL COMMENT '拒绝原因' AFTER `status`,
    ADD COLUMN `reviewed_by` VARCHAR(50) DEFAULT NULL COMMENT '审核人' AFTER `reject_reason`,
    ADD COLUMN `reviewed_at` DATETIME DEFAULT NULL COMMENT '审核时间' AFTER `reviewed_by`;
