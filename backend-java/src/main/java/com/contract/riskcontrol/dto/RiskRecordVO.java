package com.contract.riskcontrol.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class RiskRecordVO {

    private Long id;
    private Long invoiceId;
    private Long contractId;
    private String invoiceNo;
    private String contractName;
    private Integer isMatch;
    private String riskLevel;
    private String riskDescription;
    private BigDecimal contractAmount;
    private BigDecimal invoiceAmount;
    private LocalDateTime createdAt;
}
