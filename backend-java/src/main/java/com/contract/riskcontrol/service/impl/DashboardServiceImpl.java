package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.contract.riskcontrol.dto.ActivityDTO;
import com.contract.riskcontrol.dto.DashboardStatsDTO;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.entity.RiskRecord;
import com.contract.riskcontrol.mapper.ContractMapper;
import com.contract.riskcontrol.mapper.InvoiceMapper;
import com.contract.riskcontrol.mapper.RiskRecordMapper;
import com.contract.riskcontrol.service.DashboardService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class DashboardServiceImpl implements DashboardService {

    private final InvoiceMapper invoiceMapper;
    private final ContractMapper contractMapper;
    private final RiskRecordMapper riskRecordMapper;

    public DashboardServiceImpl(InvoiceMapper invoiceMapper, ContractMapper contractMapper, RiskRecordMapper riskRecordMapper) {
        this.invoiceMapper = invoiceMapper;
        this.contractMapper = contractMapper;
        this.riskRecordMapper = riskRecordMapper;
    }

    @Override
    public DashboardStatsDTO getStats() {
        DashboardStatsDTO stats = new DashboardStatsDTO();
        
        stats.setPendingInvoices(countPendingInvoices());
        stats.setTotalContracts(countTotalContracts());
        stats.setRiskWarnings(countRiskWarnings());
        stats.setMonthlyApproved(countMonthlyApproved());
        
        return stats;
    }

    @Override
    public List<ActivityDTO> getRecentActivities(int limit) {
        List<ActivityDTO> activities = new ArrayList<>();
        
        List<Contract> recentContracts = contractMapper.selectList(
            new LambdaQueryWrapper<Contract>()
                .orderByDesc(Contract::getCreatedAt)
                .last("LIMIT " + limit)
        );
        
        for (Contract contract : recentContracts) {
            ActivityDTO activity = new ActivityDTO();
            activity.setId(contract.getId());
            activity.setType("contract");
            activity.setContent("合同 " + contract.getContractNo() + " 已签署上传");
            activity.setTimestamp(contract.getCreatedAt());
            activities.add(activity);
        }
        
        List<Invoice> recentInvoices = invoiceMapper.selectList(
            new LambdaQueryWrapper<Invoice>()
                .orderByDesc(Invoice::getUpdatedAt)
                .last("LIMIT " + limit)
        );
        
        for (Invoice invoice : recentInvoices) {
            ActivityDTO activity = new ActivityDTO();
            activity.setId(invoice.getId());
            
            if ("APPROVED".equals(invoice.getStatus())) {
                activity.setType("invoice_approved");
                activity.setContent("发票 " + invoice.getInvoiceNo() + " 已通过审核");
            } else if ("REJECTED".equals(invoice.getStatus())) {
                activity.setType("invoice_rejected");
                activity.setContent("发票 " + invoice.getInvoiceNo() + " 已被拒绝");
            } else {
                activity.setType("invoice_created");
                activity.setContent("发票 " + invoice.getInvoiceNo() + " 已录入系统");
            }
            
            activity.setTimestamp(invoice.getUpdatedAt());
            activities.add(activity);
        }
        
        List<RiskRecord> recentRisks = riskRecordMapper.selectList(
            new LambdaQueryWrapper<RiskRecord>()
                .orderByDesc(RiskRecord::getCreatedAt)
                .last("LIMIT " + limit)
        );
        
        for (RiskRecord risk : recentRisks) {
            ActivityDTO activity = new ActivityDTO();
            activity.setId(risk.getId());
            activity.setType("risk_" + risk.getRiskLevel().toLowerCase());
            
            String levelText = "HIGH".equals(risk.getRiskLevel()) ? "高风险" : 
                              "MEDIUM".equals(risk.getRiskLevel()) ? "中风险" : "低风险";
            activity.setContent("风控分析完成 — 发现" + levelText + "问题");
            activity.setTimestamp(risk.getCreatedAt());
            activities.add(activity);
        }
        
        activities.sort(Comparator.comparing(ActivityDTO::getTimestamp).reversed());
        
        if (activities.size() > limit) {
            activities = activities.subList(0, limit);
        }
        
        return activities;
    }

    private Integer countPendingInvoices() {
        Long count = invoiceMapper.selectCount(
            new LambdaQueryWrapper<Invoice>()
                .eq(Invoice::getStatus, "PENDING")
        );
        return count != null ? count.intValue() : 0;
    }

    private Integer countTotalContracts() {
        Long count = contractMapper.selectCount(
            new LambdaQueryWrapper<Contract>()
        );
        return count != null ? count.intValue() : 0;
    }

    private Integer countRiskWarnings() {
        Long count = riskRecordMapper.selectCount(
            new LambdaQueryWrapper<RiskRecord>()
                .eq(RiskRecord::getRiskLevel, "HIGH")
        );
        return count != null ? count.intValue() : 0;
    }

    private Integer countMonthlyApproved() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfMonth = now.with(TemporalAdjusters.firstDayOfMonth()).toLocalDate().atStartOfDay();
        LocalDateTime endOfMonth = now.with(TemporalAdjusters.lastDayOfMonth()).toLocalDate().atTime(23, 59, 59);
        
        Long count = invoiceMapper.selectCount(
            new LambdaQueryWrapper<Invoice>()
                .eq(Invoice::getStatus, "APPROVED")
                .between(Invoice::getUpdatedAt, startOfMonth, endOfMonth)
        );
        return count != null ? count.intValue() : 0;
    }
}