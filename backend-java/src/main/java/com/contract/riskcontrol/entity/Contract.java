package com.contract.riskcontrol.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_contract")
public class Contract implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("contract_no")
    private String contractNo;

    @TableField("contract_name")
    private String contractName;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("contract_amount")
    private BigDecimal contractAmount;

    @TableField("single_payment_limit")
    private BigDecimal singlePaymentLimit;

    @TableField("sign_date")
    private LocalDate signDate;

    @TableField("expiry_date")
    private LocalDate expiryDate;

    @TableField("file_url")
    private String fileUrl;

    @TableField("file_md5")
    private String fileMd5;

    @TableField(exist = false)
    private String presignedFileUrl;

    /** 供应商名称，列表查询时联查填充，不落库 */
    @TableField(exist = false)
    private String supplierName;

    @TableField("status")
    private Integer status;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
