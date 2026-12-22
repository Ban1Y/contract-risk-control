package com.contract.riskcontrol.service;

import com.contract.riskcontrol.entity.ApprovalTask;
import com.contract.riskcontrol.entity.Reimbursement;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.mapper.ApprovalTaskMapper;
import com.contract.riskcontrol.mapper.ReimbursementMapper;
import com.contract.riskcontrol.service.impl.ApprovalWorkflowServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("报销多级审批流测试")
class ApprovalWorkflowServiceTest {

    @Mock
    private ApprovalTaskMapper approvalTaskMapper;

    @Mock
    private ReimbursementMapper reimbursementMapper;

    @Mock
    private NotificationService notificationService;

    private ApprovalWorkflowServiceImpl workflowService;

    @BeforeEach
    void setUp() {
        workflowService = new ApprovalWorkflowServiceImpl(
                approvalTaskMapper, reimbursementMapper, notificationService, new BigDecimal("5000"));
    }

    private Reimbursement reimbursement(String amount, String status) {
        Reimbursement reimbursement = new Reimbursement();
        reimbursement.setId(1L);
        reimbursement.setReimbursementNo("BX-001");
        reimbursement.setApplicantName("alice");
        reimbursement.setAmount(new BigDecimal(amount));
        reimbursement.setStatus(status);
        return reimbursement;
    }

    private ApprovalTask task(long id, int stepNo, String name, String role, String status) {
        ApprovalTask task = new ApprovalTask();
        task.setId(id);
        task.setReimbursementId(1L);
        task.setStepNo(stepNo);
        task.setStepName(name);
        task.setRequiredRole(role);
        task.setStatus(status);
        return task;
    }

    @Test
    @DisplayName("金额达到阈值生成两级审批：财务初审 + 管理员终审")
    void initFlowHighAmountCreatesTwoSteps() {
        Reimbursement reimbursement = reimbursement("8000.00", "PENDING");
        when(approvalTaskMapper.insert(any(ApprovalTask.class))).thenReturn(1);

        List<ApprovalTask> tasks = workflowService.initFlow(reimbursement);

        assertEquals(2, tasks.size());
        assertEquals("财务初审", tasks.get(0).getStepName());
        assertEquals("FINANCE", tasks.get(0).getRequiredRole());
        assertEquals("管理员终审", tasks.get(1).getStepName());
        assertEquals("ADMIN", tasks.get(1).getRequiredRole());
        verify(approvalTaskMapper, times(2)).insert(any(ApprovalTask.class));
        verify(notificationService).sendToRoles(eq(List.of("FINANCE")), anyString(), anyString(),
                eq("WARNING"), eq("REIMBURSEMENT"), eq(1L));
    }

    @Test
    @DisplayName("金额低于阈值只生成财务初审一级")
    void initFlowLowAmountCreatesOneStep() {
        Reimbursement reimbursement = reimbursement("1000.00", "PENDING");
        when(approvalTaskMapper.insert(any(ApprovalTask.class))).thenReturn(1);

        List<ApprovalTask> tasks = workflowService.initFlow(reimbursement);

        assertEquals(1, tasks.size());
        assertEquals("FINANCE", tasks.get(0).getRequiredRole());
    }

    @Test
    @DisplayName("财务初审通过：流转到管理员终审，报销单仍为 PENDING")
    void firstStepApproveAdvancesToNextStep() {
        Reimbursement reimbursement = reimbursement("8000.00", "PENDING");
        ApprovalTask first = task(11L, 1, "财务初审", "FINANCE", "PENDING");
        ApprovalTask second = task(12L, 2, "管理员终审", "ADMIN", "PENDING");
        List<ApprovalTask> tasks = new ArrayList<>(List.of(first, second));
        when(reimbursementMapper.selectById(1L)).thenReturn(reimbursement);
        when(approvalTaskMapper.selectList(any())).thenReturn(tasks);
        when(approvalTaskMapper.updateById(any(ApprovalTask.class))).thenReturn(1);

        Reimbursement result = workflowService.decide(1L, "APPROVE", "金额核对无误", "bob", "FINANCE");

        assertEquals("PENDING", result.getStatus());
        assertEquals("APPROVED", first.getStatus());
        assertEquals("bob", first.getApprover());
        assertEquals("金额核对无误", first.getComment());
        assertEquals("PENDING", second.getStatus());
        verify(notificationService).sendToRoles(eq(List.of("ADMIN")), anyString(), anyString(),
                eq("WARNING"), eq("REIMBURSEMENT"), eq(1L));
    }

    @Test
    @DisplayName("管理员终审通过：报销单变为 APPROVED")
    void finalStepApproveCompletesReimbursement() {
        Reimbursement reimbursement = reimbursement("8000.00", "PENDING");
        ApprovalTask first = task(11L, 1, "财务初审", "FINANCE", "APPROVED");
        ApprovalTask second = task(12L, 2, "管理员终审", "ADMIN", "PENDING");
        when(reimbursementMapper.selectById(1L)).thenReturn(reimbursement);
        when(approvalTaskMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(first, second)));
        when(approvalTaskMapper.updateById(any(ApprovalTask.class))).thenReturn(1);

        Reimbursement result = workflowService.decide(1L, "APPROVE", null, "admin", "ADMIN");

        assertEquals("APPROVED", result.getStatus());
        assertEquals("admin", result.getApprovedBy());
        assertNotNull(result.getApprovedAt());
        assertEquals("APPROVED", second.getStatus());
        verify(notificationService).send(eq("alice"), anyString(), anyString(),
                eq("SUCCESS"), eq("REIMBURSEMENT"), eq(1L));
    }

    @Test
    @DisplayName("拒绝必须填写意见，否则返回 400")
    void rejectRequiresComment() {
        Reimbursement reimbursement = reimbursement("8000.00", "PENDING");
        ApprovalTask first = task(11L, 1, "财务初审", "FINANCE", "PENDING");
        when(reimbursementMapper.selectById(1L)).thenReturn(reimbursement);
        when(approvalTaskMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(first)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> workflowService.decide(1L, "REJECT", " ", "bob", "FINANCE"));
        assertEquals(400, ex.getCode());
        verify(approvalTaskMapper, never()).updateById(any(ApprovalTask.class));
    }

    @Test
    @DisplayName("任一级拒绝：报销单 REJECTED，剩余步骤自动 SKIPPED")
    void rejectStopsRemainingSteps() {
        Reimbursement reimbursement = reimbursement("8000.00", "PENDING");
        ApprovalTask first = task(11L, 1, "财务初审", "FINANCE", "PENDING");
        ApprovalTask second = task(12L, 2, "管理员终审", "ADMIN", "PENDING");
        when(reimbursementMapper.selectById(1L)).thenReturn(reimbursement);
        when(approvalTaskMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(first, second)));
        when(approvalTaskMapper.updateById(any(ApprovalTask.class))).thenReturn(1);

        Reimbursement result = workflowService.decide(1L, "REJECT", "发票缺失", "bob", "FINANCE");

        assertEquals("REJECTED", result.getStatus());
        assertEquals("REJECTED", first.getStatus());
        assertEquals("SKIPPED", second.getStatus());
        verify(notificationService).send(eq("alice"), anyString(), anyString(),
                eq("DANGER"), eq("REIMBURSEMENT"), eq(1L));
    }

    @Test
    @DisplayName("非当前步骤审批角色且非管理员：拒绝越权（403）")
    void roleNotAllowedRejects() {
        Reimbursement reimbursement = reimbursement("8000.00", "PENDING");
        ApprovalTask first = task(11L, 1, "财务初审", "FINANCE", "PENDING");
        when(reimbursementMapper.selectById(1L)).thenReturn(reimbursement);
        when(approvalTaskMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(first)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> workflowService.decide(1L, "APPROVE", null, "legal", "LEGAL"));
        assertEquals(403, ex.getCode());
    }

    @Test
    @DisplayName("已结束报销单不可再次审批")
    void nonPendingReimbursementRejected() {
        when(reimbursementMapper.selectById(1L)).thenReturn(reimbursement("8000.00", "APPROVED"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> workflowService.decide(1L, "APPROVE", null, "admin", "ADMIN"));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("存量无任务单据兼容单步审批")
    void legacyReviewWithoutTasks() {
        Reimbursement reimbursement = reimbursement("800.00", "PENDING");
        when(reimbursementMapper.selectById(1L)).thenReturn(reimbursement);
        when(approvalTaskMapper.selectList(any())).thenReturn(List.of());
        when(reimbursementMapper.updateById(any(Reimbursement.class))).thenReturn(1);

        Reimbursement result = workflowService.legacyReview(1L, "APPROVED", "admin");

        assertEquals("APPROVED", result.getStatus());
        assertEquals("admin", result.getApprovedBy());
    }
}
