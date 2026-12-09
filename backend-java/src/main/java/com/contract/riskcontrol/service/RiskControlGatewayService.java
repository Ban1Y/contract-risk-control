package com.contract.riskcontrol.service;

import com.contract.riskcontrol.dto.RiskAnalysisRequest;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;

public interface RiskControlGatewayService {

    RiskAnalysisResponse analyzeRisk(Long invoiceId, Long contractId);

    RiskAnalysisResponse sendToPythonService(RiskAnalysisRequest request);
}
