package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.ApprovalDecisionRequest;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.entity.ApprovalTask;
import com.contract.riskcontrol.entity.Reimbursement;
import com.contract.riskcontrol.service.ApprovalWorkflowService;
import com.contract.riskcontrol.service.ReimbursementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "报销管理", description = "报销单创建、多级审批流与进度查询接口")
@RestController
@RequestMapping("/api/reimbursements")
public class ReimbursementController {

    private final ReimbursementService reimbursementService;
    private final ApprovalWorkflowService approvalWorkflowService;

    public ReimbursementController(ReimbursementService reimbursementService,
                                   ApprovalWorkflowService approvalWorkflowService) {
        this.reimbursementService = reimbursementService;
        this.approvalWorkflowService = approvalWorkflowService;
    }

    @Operation(summary = "分页查询报销单", description = "支持按单号、状态筛选")
    @GetMapping
    public Result<Page<Reimbursement>> pageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "报销单号") @RequestParam(required = false) String reimbursementNo,
            @Parameter(description = "状态: PENDING/APPROVED/REJECTED") @RequestParam(required = false) String status) {

        return Result.success(reimbursementService.pageList(pageNum, pageSize, status, reimbursementNo));
    }

    @Operation(summary = "查询报销单详情")
    @GetMapping("/{id}")
    public Result<Reimbursement> getById(@PathVariable Long id) {
        Reimbursement reimbursement = reimbursementService.getById(id);
        if (reimbursement == null) {
            return Result.error(404, "报销单不存在");
        }
        return Result.success(reimbursement);
    }

    @Operation(summary = "查询报销审批进度", description = "按步骤顺序返回各级审批任务及结果")
    @GetMapping("/{id}/approvals")
    public Result<List<ApprovalTask>> listApprovals(@PathVariable Long id) {
        if (reimbursementService.getById(id) == null) {
            return Result.error(404, "报销单不存在");
        }
        return Result.success(approvalWorkflowService.listTasks(id));
    }

    @Operation(summary = "创建报销单", description = "创建后进入待审批状态并按金额生成多级审批任务")
    @PostMapping
    public Result<Reimbursement> create(@RequestBody Reimbursement reimbursement, Authentication authentication) {
        if (reimbursement.getInvoiceId() == null) {
            return Result.error(400, "请选择关联发票");
        }
        if (reimbursement.getAmount() == null
                || reimbursement.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return Result.error(400, "报销金额必须大于 0");
        }
        if (StringUtils.hasText(authentication != null ? authentication.getName() : null)) {
            reimbursement.setApplicantName(authentication.getName());
        }

        return Result.success(reimbursementService.createReimbursement(reimbursement));
    }

    @Operation(summary = "审批报销单（多级）", description = "通过或拒绝当前待审批步骤；拒绝时必须填写意见；最后一级通过后报销单整体通过")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PutMapping("/{id}/approve")
    public Result<Reimbursement> approve(
            @PathVariable Long id,
            @RequestBody ApprovalDecisionRequest request,
            Authentication authentication) {
        String reviewer = authentication != null ? authentication.getName() : null;
        String role = resolveRole(authentication);
        Reimbursement updated = approvalWorkflowService.decide(
                id,
                request != null ? request.getDecision() : null,
                request != null ? request.getComment() : null,
                reviewer, role);
        return Result.success(updated);
    }

    @Operation(summary = "审批报销单（兼容旧版）", description = "单步兼容接口：APPROVED 通过当前步骤，REJECTED 拒绝当前步骤")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PutMapping("/{id}/status")
    public Result<Void> review(
            @PathVariable Long id,
            @Parameter(description = "状态: APPROVED/REJECTED") @RequestParam String status,
            Authentication authentication) {

        String reviewer = authentication != null ? authentication.getName() : null;
        boolean success = reimbursementService.review(id, status, reviewer);
        return success ? Result.success() : Result.error("更新状态失败");
    }

    @Operation(summary = "删除报销单", description = "逻辑删除报销单")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        return reimbursementService.removeById(id) ? Result.success() : Result.error("删除失败");
    }

    private String resolveRole(Authentication authentication) {
        if (authentication == null) {
            return "";
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring(5))
                .findFirst()
                .orElse("");
    }
}
