-- ============================================
-- V4：报销多级审批任务表
-- 每张报销单按金额生成 1~N 条顺序审批任务，
-- 由审批人逐级通过/拒绝，驱动报销单最终状态。
-- ============================================
CREATE TABLE IF NOT EXISTS `t_approval_task` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `reimbursement_id` BIGINT NOT NULL COMMENT '报销单ID',
    `step_no` INT NOT NULL COMMENT '审批步骤序号(从1开始)',
    `step_name` VARCHAR(50) NOT NULL COMMENT '审批步骤名称',
    `required_role` VARCHAR(20) NOT NULL COMMENT '允许审批的角色: FINANCE/ADMIN等',
    `approver` VARCHAR(50) DEFAULT NULL COMMENT '实际审批人',
    `status` VARCHAR(20) DEFAULT 'PENDING' COMMENT '状态: PENDING-待审批, APPROVED-已通过, REJECTED-已拒绝, SKIPPED-已跳过',
    `comment` VARCHAR(500) DEFAULT NULL COMMENT '审批意见/拒绝原因',
    `acted_at` DATETIME DEFAULT NULL COMMENT '审批时间',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_reimbursement_step` (`reimbursement_id`, `step_no`),
    KEY `idx_task_role_status` (`required_role`, `status`),
    KEY `idx_task_reimbursement` (`reimbursement_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='审批任务表';
