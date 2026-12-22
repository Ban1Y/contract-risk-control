package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.contract.riskcontrol.entity.ApprovalTask;
import com.contract.riskcontrol.entity.Reimbursement;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.mapper.ApprovalTaskMapper;
import com.contract.riskcontrol.mapper.ReimbursementMapper;
import com.contract.riskcontrol.service.ApprovalWorkflowService;
import com.contract.riskcontrol.service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 审批流实现：
 * - 所有报销单至少经过「财务初审（FINANCE）」；
 * - 金额达到阈值（默认 5000）追加「管理员终审（ADMIN）」；
 * - 任一环节拒绝即终止剩余任务，报销单置为 REJECTED；
 * - 全部任务通过后报销单置为 APPROVED。
 */
@Slf4j
@Service
public class ApprovalWorkflowServiceImpl implements ApprovalWorkflowService {

    private static final String STEP_APPROVED = "APPROVED";
    private static final String STEP_REJECTED = "REJECTED";
    private static final String STEP_PENDING = "PENDING";
    private static final String STEP_SKIPPED = "SKIPPED";

    private final ApprovalTaskMapper approvalTaskMapper;
    private final ReimbursementMapper reimbursementMapper;
    private final NotificationService notificationService;
    private final BigDecimal adminThreshold;

    public ApprovalWorkflowServiceImpl(
            ApprovalTaskMapper approvalTaskMapper,
            ReimbursementMapper reimbursementMapper,
            NotificationService notificationService,
            @Value("${app.approval.admin-threshold:5000}") BigDecimal adminThreshold) {
        this.approvalTaskMapper = approvalTaskMapper;
        this.reimbursementMapper = reimbursementMapper;
        this.notificationService = notificationService;
        this.adminThreshold = adminThreshold;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<ApprovalTask> initFlow(Reimbursement reimbursement) {
        List<ApprovalTask> tasks = buildTasks(reimbursement);
        for (ApprovalTask task : tasks) {
            approvalTaskMapper.insert(task);
        }
        notifySafely(List.of("FINANCE"), "待审批报销单",
                String.format("报销单 %s（申请人 %s，金额 ¥%s）已提交，等待财务初审。",
                        reimbursement.getReimbursementNo(), safeName(reimbursement.getApplicantName()),
                        reimbursement.getAmount()),
                "WARNING", reimbursement.getId());
        return tasks;
    }

    private List<ApprovalTask> buildTasks(Reimbursement reimbursement) {
        ApprovalTask first = new ApprovalTask();
        first.setReimbursementId(reimbursement.getId());
        first.setStepNo(1);
        first.setStepName("财务初审");
        first.setRequiredRole("FINANCE");
        first.setStatus(STEP_PENDING);

        boolean needAdminFinal = reimbursement.getAmount() == null
                || adminThreshold == null
                || reimbursement.getAmount().compareTo(adminThreshold) >= 0;
        if (!needAdminFinal) {
            return List.of(first);
        }

        ApprovalTask second = new ApprovalTask();
        second.setReimbursementId(reimbursement.getId());
        second.setStepNo(2);
        second.setStepName("管理员终审");
        second.setRequiredRole("ADMIN");
        second.setStatus(STEP_PENDING);
        return List.of(first, second);
    }

    @Override
    public List<ApprovalTask> listTasks(Long reimbursementId) {
        return approvalTaskMapper.selectList(new LambdaQueryWrapper<ApprovalTask>()
                .eq(ApprovalTask::getReimbursementId, reimbursementId)
                .orderByAsc(ApprovalTask::getStepNo));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Reimbursement decide(Long reimbursementId, String decision, String comment,
                                String reviewer, String reviewerRole) {
        String normalizedDecision = normalizeDecision(decision);
        Reimbursement reimbursement = reimbursementMapper.selectById(reimbursementId);
        if (reimbursement == null) {
            throw new BusinessException(404, "报销单不存在: " + reimbursementId);
        }
        if (!"PENDING".equals(reimbursement.getStatus())) {
            throw new BusinessException(400, "报销单当前状态不可审批: " + reimbursement.getStatus());
        }

        List<ApprovalTask> tasks = listTasks(reimbursementId);
        if (tasks.isEmpty()) {
            // 存量报销单（V4 迁移前创建）没有审批任务，按旧版单步逻辑直接处理
            return applyLegacyDecision(reimbursement, normalizedDecision, comment, reviewer);
        }

        ApprovalTask current = tasks.stream()
                .filter(task -> STEP_PENDING.equals(task.getStatus()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(400, "该报销单没有待处理的审批步骤"));

        boolean allowed = "ADMIN".equals(reviewerRole)
                || current.getRequiredRole().equals(reviewerRole);
        if (!allowed) {
            throw new BusinessException(403,
                    "当前步骤「" + current.getStepName() + "」需由 " + current.getRequiredRole() + " 角色审批");
        }

        if ("REJECT".equals(normalizedDecision)) {
            if (!StringUtils.hasText(comment)) {
                throw new BusinessException(400, "拒绝审批时必须填写审批意见");
            }
            current.setStatus(STEP_REJECTED);
            current.setApprover(reviewer);
            current.setComment(comment.trim());
            current.setActedAt(LocalDateTime.now());
            approvalTaskMapper.updateById(current);

            for (ApprovalTask task : tasks) {
                if (!task.getId().equals(current.getId()) && STEP_PENDING.equals(task.getStatus())) {
                    task.setStatus(STEP_SKIPPED);
                    task.setComment("前序步骤已拒绝，自动跳过");
                    approvalTaskMapper.updateById(task);
                }
            }

            reimbursement.setStatus("REJECTED");
            reimbursement.setApprovedBy(reviewer);
            reimbursement.setApprovedAt(LocalDateTime.now());
            reimbursementMapper.updateById(reimbursement);

            notifyApplicant(reimbursement, "报销单被拒绝",
                    String.format("报销单 %s 在「%s」环节被 %s 拒绝，原因：%s",
                            reimbursement.getReimbursementNo(), current.getStepName(), reviewer, comment.trim()),
                    "DANGER");
            return reimbursement;
        }

        current.setStatus(STEP_APPROVED);
        current.setApprover(reviewer);
        current.setComment(StringUtils.hasText(comment) ? comment.trim() : null);
        current.setActedAt(LocalDateTime.now());
        approvalTaskMapper.updateById(current);

        ApprovalTask next = tasks.stream()
                .filter(task -> STEP_PENDING.equals(task.getStatus()))
                .findFirst()
                .orElse(null);

        if (next != null) {
            reimbursementMapper.updateById(reimbursement);
            notifySafely(List.of(next.getRequiredRole()), "待审批报销单",
                    String.format("报销单 %s 已通过「%s」，等待「%s」审批。",
                            reimbursement.getReimbursementNo(), current.getStepName(), next.getStepName()),
                    "WARNING", reimbursement.getId());
            notifyApplicant(reimbursement, "报销单进入下一级审批",
                    String.format("报销单 %s 已通过「%s」，当前等待「%s」。",
                            reimbursement.getReimbursementNo(), current.getStepName(), next.getStepName()),
                    "INFO");
            return reimbursement;
        }

        reimbursement.setStatus("APPROVED");
        reimbursement.setApprovedBy(reviewer);
        reimbursement.setApprovedAt(LocalDateTime.now());
        reimbursementMapper.updateById(reimbursement);
        notifyApplicant(reimbursement, "报销单已审批通过",
                String.format("报销单 %s（¥%s）已完成全部审批。",
                        reimbursement.getReimbursementNo(), reimbursement.getAmount()),
                "SUCCESS");
        return reimbursement;
    }

    private Reimbursement applyLegacyDecision(Reimbursement reimbursement, String normalizedDecision,
                                              String comment, String reviewer) {
        reimbursement.setStatus("REJECT".equals(normalizedDecision) ? "REJECTED" : "APPROVED");
        reimbursement.setApprovedBy(reviewer);
        reimbursement.setApprovedAt(LocalDateTime.now());
        reimbursementMapper.updateById(reimbursement);
        notifyApplicant(reimbursement,
                "APPROVED".equals(reimbursement.getStatus()) ? "报销单已审批通过" : "报销单被拒绝",
                String.format("报销单 %s 已由 %s 处理，结果：%s%s",
                        reimbursement.getReimbursementNo(), reviewer, reimbursement.getStatus(),
                        StringUtils.hasText(comment) ? "，意见：" + comment : ""),
                "REJECTED".equals(reimbursement.getStatus()) ? "DANGER" : "SUCCESS");
        return reimbursement;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Reimbursement legacyReview(Long id, String status, String reviewer) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if ("APPROVED".equals(normalized)) {
            return decide(id, "APPROVE", null, reviewer, "ADMIN");
        }
        if ("REJECTED".equals(normalized)) {
            return decide(id, "REJECT", "审批拒绝", reviewer, "ADMIN");
        }
        throw new BusinessException(400, "非法的审批状态: " + status + "，请使用 APPROVE/REJECT 或新审批接口");
    }

    private String normalizeDecision(String decision) {
        String normalized = decision == null ? "" : decision.trim().toUpperCase();
        if ("APPROVE".equals(normalized) || "APPROVED".equals(normalized)) {
            return "APPROVE";
        }
        if ("REJECT".equals(normalized) || "REJECTED".equals(normalized)) {
            return "REJECT";
        }
        throw new BusinessException(400, "非法的审批决定: " + decision + "，可选 APPROVE/REJECT");
    }

    private void notifyApplicant(Reimbursement reimbursement, String title, String content, String type) {
        String applicant = reimbursement.getApplicantName();
        if (!StringUtils.hasText(applicant)) {
            return;
        }
        try {
            notificationService.send(applicant, title, content, type, "REIMBURSEMENT", reimbursement.getId());
        } catch (Exception e) {
            log.warn("发送申请人通知失败: reimbursementId={}, error={}", reimbursement.getId(), e.getMessage());
        }
    }

    private void notifySafely(List<String> roles, String title, String content, String type, Long bizId) {
        try {
            notificationService.sendToRoles(roles, title, content, type, "REIMBURSEMENT", bizId);
        } catch (Exception e) {
            log.warn("发送角色通知失败: roles={}, error={}", roles, e.getMessage());
        }
    }

    private String safeName(String name) {
        return StringUtils.hasText(name) ? name : "未知";
    }
}
