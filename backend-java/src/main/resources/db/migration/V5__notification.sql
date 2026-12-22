-- ============================================
-- V5：站内消息通知表
-- 按用户名投递，记录业务类型与关联业务ID，
-- 支持未读数查询与单条/全部已读。
-- ============================================
CREATE TABLE IF NOT EXISTS `t_notification` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username` VARCHAR(50) NOT NULL COMMENT '接收人用户名',
    `title` VARCHAR(200) NOT NULL COMMENT '通知标题',
    `content` VARCHAR(1000) DEFAULT NULL COMMENT '通知内容',
    `type` VARCHAR(20) DEFAULT 'INFO' COMMENT '通知类型: INFO/SUCCESS/WARNING/DANGER',
    `biz_type` VARCHAR(30) DEFAULT NULL COMMENT '关联业务类型: REIMBURSEMENT/INVOICE/RISK等',
    `biz_id` BIGINT DEFAULT NULL COMMENT '关联业务ID',
    `is_read` TINYINT DEFAULT 0 COMMENT '是否已读: 0-未读, 1-已读',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_notification_user_read` (`username`, `is_read`),
    KEY `idx_notification_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='站内消息通知表';
