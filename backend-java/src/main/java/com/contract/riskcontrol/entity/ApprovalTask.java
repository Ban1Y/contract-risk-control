package com.contract.riskcontrol.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("t_approval_task")
public class ApprovalTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("reimbursement_id")
    private Long reimbursementId;

    @TableField("step_no")
    private Integer stepNo;

    @TableField("step_name")
    private String stepName;

    @TableField("required_role")
    private String requiredRole;

    @TableField("approver")
    private String approver;

    @TableField("status")
    private String status;

    @TableField("comment")
    private String comment;

    @TableField("acted_at")
    private LocalDateTime actedAt;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
