package com.contract.riskcontrol.service;

import com.contract.riskcontrol.entity.ApprovalTask;
import com.contract.riskcontrol.entity.Reimbursement;

import java.util.List;

/**
 * 报销多级审批流：按金额生成顺序审批任务，逐级通过/拒绝并驱动报销单状态与站内通知。
 */
public interface ApprovalWorkflowService {

    /**
     * 为报销单生成审批任务并通知第一级审批角色。
     */
    List<ApprovalTask> initFlow(Reimbursement reimbursement);

    /**
     * 查询报销单的审批任务（按步骤序号升序）。
     */
    List<ApprovalTask> listTasks(Long reimbursementId);

    /**
     * 处理当前待审批任务。
     *
     * @param decision     APPROVE / REJECT
     * @param comment      审批意见，拒绝时必填
     * @param reviewer     审批人用户名
     * @param reviewerRole 审批人角色；ADMIN 可越级审批任意步骤
     * @return 更新后的报销单
     */
    Reimbursement decide(Long reimbursementId, String decision, String comment,
                         String reviewer, String reviewerRole);

    /**
     * 兼容旧版单步状态接口：APPROVED 等价于以管理员身份通过当前步骤，REJECTED 等价于拒绝。
     */
    Reimbursement legacyReview(Long id, String status, String reviewer);
}
