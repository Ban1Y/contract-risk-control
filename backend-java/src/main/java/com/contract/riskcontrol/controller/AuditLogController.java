package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.entity.AuditLog;
import com.contract.riskcontrol.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "操作审计", description = "审计日志查询接口（仅管理员）")
@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Operation(summary = "分页查询审计日志", description = "支持按操作人、请求路径、成功/失败筛选")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public Result<Page<AuditLog>> pageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "操作人") @RequestParam(required = false) String username,
            @Parameter(description = "请求路径关键字") @RequestParam(required = false) String requestUri,
            @Parameter(description = "是否成功: 1-成功, 0-失败") @RequestParam(required = false) Integer success) {

        Page<AuditLog> page = auditLogService.pageList(pageNum, pageSize, username, requestUri, success);
        return Result.success(page);
    }
}
