package com.contract.riskcontrol.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class RiskAnalysisResponse {

    private Boolean isMatch;
    private BigDecimal invoiceAmount;
    private BigDecimal contractLimit;
    private String riskLevel;
    private String riskDescription;
    private String contractReference;
}
