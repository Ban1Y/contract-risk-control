package com.contract.riskcontrol.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class RiskAnalysisResponse {

    private Boolean isMatch;
    private BigDecimal invoiceAmount;
    private BigDecimal contractLimit;
    private String riskLevel;
    private String riskDescription;
    private String contractReference;
    /** 分析模式：LLM 为完整语义核验，其余值代表降级 */
    private String analysisMode;
    /** 是否为降级结论（未完成合同原文语义核验） */
    private Boolean degraded;
    /** 结构化风险项列表，前端直接渲染，不再自行推导 */
    private List<RiskItem> risks;
    /** 供应商信用分（0-100），用于前端风险雷达展示 */
    private BigDecimal supplierCreditScore;
}
