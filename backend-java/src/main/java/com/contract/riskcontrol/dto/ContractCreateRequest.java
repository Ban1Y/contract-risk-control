package com.contract.riskcontrol.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ContractCreateRequest {

    @NotBlank(message = "合同编号不能为空")
    private String contractNo;

    @NotBlank(message = "合同名称不能为空")
    private String contractName;

    @NotNull(message = "供应商ID不能为空")
    private Long supplierId;

    @NotNull(message = "合同金额不能为空")
    @DecimalMin(value = "0.01", message = "合同金额必须大于0")
    private BigDecimal contractAmount;

    private BigDecimal singlePaymentLimit;

    private LocalDate signDate;

    private LocalDate expiryDate;
}
