package com.contract.riskcontrol.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class RiskAnalysisRequest {

    private Long invoiceId;
    private String invoiceNo;
    private BigDecimal invoiceAmount;
    private BigDecimal taxAmount;
    private Long supplierId;
    private Long contractId;
    private String contractUrl;
}
