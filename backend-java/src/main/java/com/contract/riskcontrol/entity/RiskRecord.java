package com.contract.riskcontrol.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_risk_record")
public class RiskRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("invoice_id")
    private Long invoiceId;

    @TableField("contract_id")
    private Long contractId;

    @TableField("is_match")
    private Integer isMatch;

    @TableField("risk_level")
    private String riskLevel;

    @TableField("risk_description")
    private String riskDescription;

    @TableField("contract_amount")
    private BigDecimal contractAmount;

    @TableField("invoice_amount")
    private BigDecimal invoiceAmount;

    @TableField("analysis_result")
    private String analysisResult;

    @TableField("created_at")
    private LocalDateTime createdAt;
}