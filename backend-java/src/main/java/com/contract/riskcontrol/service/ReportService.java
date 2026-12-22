package com.contract.riskcontrol.service;

public interface ReportService {

    /**
     * 导出业务报表为 CSV（UTF-8 BOM，Excel 可直接打开）。
     *
     * @param type   invoices / contracts / reimbursements / risk
     * @param status 可选状态筛选：发票审核状态 / 合同 0|1 / 报销状态 / 风险等级
     */
    byte[] exportCsv(String type, String status);
}
