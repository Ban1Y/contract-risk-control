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
    private String contractName;
    private BigDecimal contractLimit;
    private BigDecimal contractAmount;
    private String contractUrl;
    /** 合同文件 MD5，用于 Python 侧索引幂等与结论缓存 */
    private String contractMd5;
    /** 供应商信用分（0-100），参与风险等级判定 */
    private BigDecimal supplierCreditScore;
    /** 供应商名称，用于结论描述与展示 */
    private String supplierName;
}
