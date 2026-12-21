package com.contract.riskcontrol.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_invoice")
public class Invoice implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("invoice_no")
    private String invoiceNo;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("contract_id")
    private Long contractId;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("tax_amount")
    private BigDecimal taxAmount;

    @TableField("total_amount")
    private BigDecimal totalAmount;

    @TableField("invoice_date")
    private LocalDate invoiceDate;

    @TableField("invoice_type")
    private String invoiceType;

    @TableField("status")
    private String status;

    /** 供应商名称，列表查询时联查填充，不落库 */
    @TableField(exist = false)
    private String supplierName;

    @TableField("reject_reason")
    private String rejectReason;

    @TableField("reviewed_by")
    private String reviewedBy;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
