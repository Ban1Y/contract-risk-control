package com.contract.riskcontrol.service;

import com.contract.riskcontrol.dto.ActivityDTO;
import com.contract.riskcontrol.dto.DashboardStatsDTO;

import java.util.List;

public interface DashboardService {
    DashboardStatsDTO getStats();
    List<ActivityDTO> getRecentActivities(int limit);
}