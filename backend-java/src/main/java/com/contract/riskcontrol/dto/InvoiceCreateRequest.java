package com.contract.riskcontrol.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class InvoiceCreateRequest {

    @NotBlank(message = "发票号码不能为空")
    private String invoiceNo;

    @NotNull(message = "供应商ID不能为空")
    private Long supplierId;

    private Long contractId;

    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0.01", message = "金额必须大于0")
    private BigDecimal amount;

    @NotNull(message = "税额不能为空")
    @DecimalMin(value = "0", message = "税额不能为负数")
    private BigDecimal taxAmount;

    private LocalDate invoiceDate;

    private String invoiceType;
}
