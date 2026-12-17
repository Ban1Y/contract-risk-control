package com.contract.riskcontrol.controller;

import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;
import com.contract.riskcontrol.service.RiskControlGatewayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@Tag(name = "风控分析", description = "风控分析相关接口")
@RestController
@RequestMapping("/api/risk")
public class RiskControlController {

    private final RiskControlGatewayService riskControlGatewayService;

    public RiskControlController(RiskControlGatewayService riskControlGatewayService) {
        this.riskControlGatewayService = riskControlGatewayService;
    }

    @Operation(summary = "启动风控分析", description = "对指定发票和合同进行AI风控分析")
    @PostMapping("/analyze")
    public Result<RiskAnalysisResponse> analyzeRisk(
            @Parameter(description = "发票ID") @RequestParam Long invoiceId,
            @Parameter(description = "合同ID") @RequestParam Long contractId) {
        
        try {
            RiskAnalysisResponse response = riskControlGatewayService.analyzeRisk(invoiceId, contractId);
            return Result.success(response);
        } catch (Exception e) {
            return Result.error("风控分析失败: " + e.getMessage());
        }
    }
}
