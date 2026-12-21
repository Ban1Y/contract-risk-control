package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.AuditLog;
import com.contract.riskcontrol.mapper.AuditLogMapper;
import com.contract.riskcontrol.service.AuditLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class AuditLogServiceImpl extends ServiceImpl<AuditLogMapper, AuditLog> implements AuditLogService {

    @Override
    public void record(AuditLog auditLog) {
        try {
            this.save(auditLog);
        } catch (Exception e) {
            log.warn("[审计] 审计日志写入失败（不影响主流程）: {}", e.getMessage());
        }
    }

    @Override
    public Page<AuditLog> pageList(int pageNum, int pageSize, String username, String requestUri, Integer success) {
        LambdaQueryWrapper<AuditLog> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(username)) {
            wrapper.like(AuditLog::getUsername, username);
        }
        if (StringUtils.hasText(requestUri)) {
            wrapper.like(AuditLog::getRequestUri, requestUri);
        }
        if (success != null) {
            wrapper.eq(AuditLog::getSuccess, success);
        }

        wrapper.orderByDesc(AuditLog::getCreatedAt);
        return this.page(new Page<>(pageNum, pageSize), wrapper);
    }
}
