package com.contract.riskcontrol.dto;

import lombok.Data;

@Data
public class DashboardStatsDTO {
    private Integer pendingInvoices;
    private Integer totalContracts;
    private Integer riskWarnings;
    private Integer monthlyApproved;
}