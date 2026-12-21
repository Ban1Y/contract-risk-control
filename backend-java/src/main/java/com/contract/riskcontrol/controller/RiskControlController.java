package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;
import com.contract.riskcontrol.dto.RiskRecordVO;
import com.contract.riskcontrol.service.RiskControlGatewayService;
import com.contract.riskcontrol.service.RiskRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "风控分析", description = "风控分析相关接口")
@RestController
@RequestMapping("/api/risk")
public class RiskControlController {

    private final RiskControlGatewayService riskControlGatewayService;
    private final RiskRecordService riskRecordService;

    public RiskControlController(RiskControlGatewayService riskControlGatewayService,
                                 RiskRecordService riskRecordService) {
        this.riskControlGatewayService = riskControlGatewayService;
        this.riskRecordService = riskRecordService;
    }

    @Operation(summary = "启动风控分析", description = "对指定发票和合同进行AI风控分析")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE', 'LEGAL')")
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

    @Operation(summary = "分页查询风控审查历史", description = "按时间倒序返回风控分析记录，可按风险等级过滤")
    @GetMapping("/records")
    public Result<Page<RiskRecordVO>> pageRecords(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "风险等级: LOW/MEDIUM/HIGH") @RequestParam(required = false) String riskLevel) {

        return Result.success(riskRecordService.pageRecords(pageNum, pageSize, riskLevel));
    }
}
