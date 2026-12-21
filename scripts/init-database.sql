-- ============================================
-- 智能财务/法务合同双向风控系统
-- 数据库初始化脚本
-- ============================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS `contract_risk_control`
DEFAULT CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE `contract_risk_control`;

-- ============================================
-- 供应商表
-- ============================================
CREATE TABLE IF NOT EXISTS `t_supplier` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `supplier_name` VARCHAR(100) NOT NULL COMMENT '供应商名称',
    `tax_no` VARCHAR(50) NOT NULL COMMENT '税号',
    `contact_person` VARCHAR(50) DEFAULT NULL COMMENT '联系人',
    `contact_phone` VARCHAR(20) DEFAULT NULL COMMENT '联系电话',
    `address` VARCHAR(200) DEFAULT NULL COMMENT '地址',
    `credit_score` DECIMAL(5,2) DEFAULT 80.00 COMMENT '信用评分(0-100)',
    `status` TINYINT DEFAULT 1 COMMENT '状态: 1-正常, 0-禁用',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除: 0-未删除, 1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tax_no` (`tax_no`),
    KEY `idx_supplier_name` (`supplier_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='供应商表';

-- ============================================
-- 合同表
-- ============================================
CREATE TABLE IF NOT EXISTS `t_contract` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `contract_no` VARCHAR(50) NOT NULL COMMENT '合同编号',
    `contract_name` VARCHAR(200) NOT NULL COMMENT '合同名称',
    `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
    `contract_amount` DECIMAL(15,2) NOT NULL COMMENT '合同总金额',
    `single_payment_limit` DECIMAL(15,2) DEFAULT NULL COMMENT '单次付款上限',
    `sign_date` DATE DEFAULT NULL COMMENT '签订日期',
    `expiry_date` DATE DEFAULT NULL COMMENT '到期日期',
    `file_url` VARCHAR(500) DEFAULT NULL COMMENT 'MinIO文件URL',
    `file_md5` VARCHAR(64) DEFAULT NULL COMMENT '文件MD5校验',
    `status` TINYINT DEFAULT 1 COMMENT '状态: 1-生效, 0-失效',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_contract_no` (`contract_no`),
    KEY `idx_supplier_id` (`supplier_id`),
    KEY `idx_expiry_date` (`expiry_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='合同表';

-- ============================================
-- 发票表
-- ============================================
CREATE TABLE IF NOT EXISTS `t_invoice` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `invoice_no` VARCHAR(50) NOT NULL COMMENT '发票号码',
    `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
    `contract_id` BIGINT DEFAULT NULL COMMENT '关联合同ID',
    `amount` DECIMAL(15,2) NOT NULL COMMENT '金额(不含税)',
    `tax_amount` DECIMAL(15,2) NOT NULL COMMENT '税额',
    `total_amount` DECIMAL(15,2) NOT NULL COMMENT '价税合计',
    `invoice_date` DATE DEFAULT NULL COMMENT '开票日期',
    `invoice_type` VARCHAR(20) DEFAULT '增值税专用发票' COMMENT '发票类型',
    `status` VARCHAR(20) DEFAULT 'PENDING' COMMENT '状态: PENDING-待审核, APPROVED-已通过, REJECTED-已拒绝',
    `reject_reason` VARCHAR(500) DEFAULT NULL COMMENT '拒绝原因',
    `reviewed_by` VARCHAR(50) DEFAULT NULL COMMENT '审核人',
    `reviewed_at` DATETIME DEFAULT NULL COMMENT '审核时间',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_invoice_no` (`invoice_no`),
    KEY `idx_supplier_id` (`supplier_id`),
    KEY `idx_contract_id` (`contract_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='发票表';

-- ============================================
-- 报销单表
-- ============================================
CREATE TABLE IF NOT EXISTS `t_reimbursement` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `reimbursement_no` VARCHAR(50) NOT NULL COMMENT '报销单号',
    `invoice_id` BIGINT NOT NULL COMMENT '发票ID',
    `applicant_id` BIGINT DEFAULT NULL COMMENT '申请人ID',
    `applicant_name` VARCHAR(50) DEFAULT NULL COMMENT '申请人姓名',
    `department` VARCHAR(50) DEFAULT NULL COMMENT '部门',
    `amount` DECIMAL(15,2) NOT NULL COMMENT '报销金额',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '报销说明',
    `status` VARCHAR(20) DEFAULT 'DRAFT' COMMENT '状态: DRAFT-草稿, PENDING-待审批, APPROVED-已通过, REJECTED-已拒绝',
    `approved_by` VARCHAR(50) DEFAULT NULL COMMENT '审批人',
    `approved_at` DATETIME DEFAULT NULL COMMENT '审批时间',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_reimbursement_no` (`reimbursement_no`),
    KEY `idx_invoice_id` (`invoice_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报销单表';

-- ============================================
-- 风控记录表
-- ============================================
CREATE TABLE IF NOT EXISTS `t_risk_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `invoice_id` BIGINT NOT NULL COMMENT '发票ID',
    `contract_id` BIGINT NOT NULL COMMENT '合同ID',
    `is_match` TINYINT DEFAULT 1 COMMENT '是否匹配: 1-匹配, 0-不匹配',
    `risk_level` VARCHAR(20) DEFAULT 'LOW' COMMENT '风险等级: LOW-低, MEDIUM-中, HIGH-高',
    `risk_description` TEXT DEFAULT NULL COMMENT '风险描述',
    `contract_amount` DECIMAL(15,2) DEFAULT NULL COMMENT '合同限额',
    `invoice_amount` DECIMAL(15,2) DEFAULT NULL COMMENT '发票金额',
    `analysis_result` JSON DEFAULT NULL COMMENT '完整分析结果(JSON)',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_invoice_id` (`invoice_id`),
    KEY `idx_contract_id` (`contract_id`),
    KEY `idx_risk_level` (`risk_level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='风控记录表';

-- ============================================
-- 操作审计日志表
-- ============================================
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

-- ============================================
-- 用户表
-- ============================================
CREATE TABLE IF NOT EXISTS `t_user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username` VARCHAR(50) NOT NULL COMMENT '用户名',
    `password` VARCHAR(100) NOT NULL COMMENT '密码(加密)',
    `real_name` VARCHAR(50) DEFAULT NULL COMMENT '真实姓名',
    `email` VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    `phone` VARCHAR(20) DEFAULT NULL COMMENT '电话',
    `role` VARCHAR(20) DEFAULT 'USER' COMMENT '角色: USER-普通员工, FINANCE-财务, LEGAL-法务, ADMIN-管理员',
    `status` TINYINT DEFAULT 1 COMMENT '状态: 1-正常, 0-禁用',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- ============================================
-- 插入测试数据
-- ============================================

-- 插入测试用户 (密码: 123456 的BCrypt加密, rounds=10)
INSERT INTO `t_user` (`username`, `password`, `real_name`, `role`, `status`) VALUES
('admin', '$2b$10$B0W7sZQU3RdEjdX9jbmqm.g.e4DDqy68Jz7OImEayG7LVTpi4UJuq', '系统管理员', 'ADMIN', 1),
('finance', '$2b$10$B0W7sZQU3RdEjdX9jbmqm.g.e4DDqy68Jz7OImEayG7LVTpi4UJuq', '财务专员', 'FINANCE', 1),
('legal', '$2b$10$B0W7sZQU3RdEjdX9jbmqm.g.e4DDqy68Jz7OImEayG7LVTpi4UJuq', '法务总监', 'LEGAL', 1);

-- 插入测试供应商
INSERT INTO `t_supplier` (`supplier_name`, `tax_no`, `contact_person`, `contact_phone`, `credit_score`) VALUES
('北京科技有限公司', '91110108MA01XXXXX1', '张三', '13800138001', 85.50),
('上海贸易发展有限公司', '91310115MA01XXXXX2', '李四', '13900139002', 92.00),
('广州制造有限公司', '91440106MA01XXXXX3', '王五', '13700137003', 78.50);

-- 插入测试合同
INSERT INTO `t_contract` (`contract_no`, `contract_name`, `supplier_id`, `contract_amount`, `single_payment_limit`, `sign_date`, `expiry_date`) VALUES
('CT-2024-001', '2024年度采购框架合同', 1, 500000.00, 50000.00, '2024-01-15', '2024-12-31'),
('CT-2024-002', 'IT运维服务协议', 2, 200000.00, 30000.00, '2024-03-01', '2025-02-28'),
('CT-2024-003', '设备采购合同', 3, 800000.00, 100000.00, '2024-02-20', '2024-08-20');

-- 插入测试发票
INSERT INTO `t_invoice` (`invoice_no`, `supplier_id`, `contract_id`, `amount`, `tax_amount`, `total_amount`, `invoice_date`, `status`) VALUES
('INV-2024-001', 1, 1, 45000.00, 5850.00, 50850.00, '2024-05-10', 'PENDING'),
('INV-2024-002', 2, 2, 28000.00, 3640.00, 31640.00, '2024-05-12', 'APPROVED'),
('INV-2024-003', 3, 3, 55000.00, 7150.00, 62150.00, '2024-05-15', 'PENDING');
