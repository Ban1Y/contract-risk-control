package com.contract.riskcontrol.controller;

import com.contract.riskcontrol.dto.ActivityDTO;
import com.contract.riskcontrol.dto.DashboardStatsDTO;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "仪表盘", description = "首页统计数据接口")
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "获取仪表盘统计数据", description = "返回待审核发票、合同总数、风险预警、本月审核通过等统计指标")
    @GetMapping("/stats")
    public Result<DashboardStatsDTO> getStats() {
        DashboardStatsDTO stats = dashboardService.getStats();
        return Result.success(stats);
    }

    @Operation(summary = "获取最近活动列表", description = "返回系统内最近发生的操作动态，如合同上传、发票审核、风控分析等")
    @GetMapping("/activities")
    public Result<List<ActivityDTO>> getActivities(
            @Parameter(description = "返回条数，默认10条") @RequestParam(defaultValue = "10") int limit) {
        List<ActivityDTO> activities = dashboardService.getRecentActivities(limit);
        return Result.success(activities);
    }
}