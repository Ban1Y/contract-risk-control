package com.contract.riskcontrol.dto;

import lombok.Data;

@Data
public class ApprovalDecisionRequest {

    /** APPROVE / REJECT（兼容 APPROVED / REJECTED） */
    private String decision;

    /** 审批意见或拒绝原因，拒绝时必填 */
    private String comment;
}
