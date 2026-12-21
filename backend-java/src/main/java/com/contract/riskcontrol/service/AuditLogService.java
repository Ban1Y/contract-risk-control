package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.entity.AuditLog;

public interface AuditLogService extends IService<AuditLog> {

    /**
     * 记录审计日志；内部吞掉异常，避免审计失败影响主业务流程。
     */
    void record(AuditLog auditLog);

    Page<AuditLog> pageList(int pageNum, int pageSize, String username, String requestUri, Integer success);
}
