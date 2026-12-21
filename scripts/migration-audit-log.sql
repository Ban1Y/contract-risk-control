-- ============================================
-- 增量迁移：操作审计日志表
-- 适用已初始化过的本地数据库（未启用 Flyway 时手动执行）
-- ============================================
USE `contract_risk_control`;

CREATE TABLE IF NOT EXISTS `t_audit_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `trace_id` VARCHAR(64) DEFAULT NULL COMMENT '链路追踪ID',
    `username` VARCHAR(50) DEFAULT NULL COMMENT '操作人',
    `role` VARCHAR(50) DEFAULT NULL COMMENT '操作人角色',
    `http_method` VARCHAR(10) NOT NULL COMMENT 'HTTP方法',
    `request_uri` VARCHAR(255) NOT NULL COMMENT '请求路径',
    `action` VARCHAR(200) DEFAULT NULL COMMENT '控制器.方法',
    `params` VARCHAR(1200) DEFAULT NULL COMMENT '请求参数（已脱敏）',
    `success` TINYINT DEFAULT 1 COMMENT '是否成功: 1-成功, 0-失败',
    `error_message` VARCHAR(500) DEFAULT NULL COMMENT '异常信息',
    `elapsed_ms` BIGINT DEFAULT NULL COMMENT '耗时(毫秒)',
    `client_ip` VARCHAR(64) DEFAULT NULL COMMENT '客户端IP',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_audit_created_at` (`created_at`),
    KEY `idx_audit_username` (`username`),
    KEY `idx_audit_trace_id` (`trace_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作审计日志表';
