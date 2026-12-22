package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;
import com.contract.riskcontrol.dto.RiskRecordVO;
import com.contract.riskcontrol.service.NotificationService;
import com.contract.riskcontrol.service.RiskControlGatewayService;
import com.contract.riskcontrol.service.RiskRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "风控分析", description = "风控分析相关接口")
@RestController
@RequestMapping("/api/risk")
public class RiskControlController {

    private final RiskControlGatewayService riskControlGatewayService;
    private final RiskRecordService riskRecordService;
    private final NotificationService notificationService;

    public RiskControlController(RiskControlGatewayService riskControlGatewayService,
                                 RiskRecordService riskRecordService,
                                 NotificationService notificationService) {
        this.riskControlGatewayService = riskControlGatewayService;
        this.riskRecordService = riskRecordService;
        this.notificationService = notificationService;
    }

    @Operation(summary = "启动风控分析", description = "对指定发票和合同进行AI风控分析")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE', 'LEGAL')")
    @PostMapping("/analyze")
    public Result<RiskAnalysisResponse> analyzeRisk(
            @Parameter(description = "发票ID") @RequestParam Long invoiceId,
            @Parameter(description = "合同ID") @RequestParam Long contractId,
            Authentication authentication) {

        try {
            RiskAnalysisResponse response = riskControlGatewayService.analyzeRisk(invoiceId, contractId);
            notifyHighRisk(response, invoiceId, contractId, authentication);
            return Result.success(response);
        } catch (Exception e) {
            return Result.error("风控分析失败: " + e.getMessage());
        }
    }

    private void notifyHighRisk(RiskAnalysisResponse response, Long invoiceId, Long contractId,
                                Authentication authentication) {
        if (response == null || !"HIGH".equalsIgnoreCase(String.valueOf(response.getRiskLevel()))) {
            return;
        }
        try {
            String title = "高风险风控预警";
            String content = String.format("发票 #%d 与合同 #%d 的风控审查结果为 HIGH：%s",
                    invoiceId, contractId,
                    StringUtils.hasText(response.getRiskDescription()) ? response.getRiskDescription() : "请及时复核");
            notificationService.sendToRoles(List.of("ADMIN", "FINANCE", "LEGAL"),
                    title, content, "DANGER", "RISK", null);
        } catch (Exception ignored) {
            // 通知失败不影响风控结论返回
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
