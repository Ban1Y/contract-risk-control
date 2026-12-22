package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.entity.Reimbursement;
import com.contract.riskcontrol.enums.ReimbursementStatus;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.mapper.ReimbursementMapper;
import com.contract.riskcontrol.service.ApprovalWorkflowService;
import com.contract.riskcontrol.service.InvoiceService;
import com.contract.riskcontrol.service.ReimbursementService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ReimbursementServiceImpl extends ServiceImpl<ReimbursementMapper, Reimbursement>
        implements ReimbursementService {

    private final InvoiceService invoiceService;
    private final ApprovalWorkflowService approvalWorkflowService;

    public ReimbursementServiceImpl(InvoiceService invoiceService,
                                    ApprovalWorkflowService approvalWorkflowService) {
        this.invoiceService = invoiceService;
        this.approvalWorkflowService = approvalWorkflowService;
    }

    @Override
    public Page<Reimbursement> pageList(int pageNum, int pageSize, String status, String reimbursementNo) {
        LambdaQueryWrapper<Reimbursement> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(status)) {
            wrapper.eq(Reimbursement::getStatus, status.trim().toUpperCase());
        }
        if (StringUtils.hasText(reimbursementNo)) {
            wrapper.like(Reimbursement::getReimbursementNo, reimbursementNo);
        }
        wrapper.orderByDesc(Reimbursement::getCreatedAt);

        Page<Reimbursement> page = this.page(new Page<>(pageNum, pageSize), wrapper);
        fillInvoiceNo(page.getRecords());
        return page;
    }

    private void fillInvoiceNo(List<Reimbursement> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> invoiceIds = records.stream()
                .map(Reimbursement::getInvoiceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (invoiceIds.isEmpty()) {
            return;
        }
        Map<Long, String> invoiceNoMap = invoiceService.listByIds(invoiceIds).stream()
                .collect(Collectors.toMap(Invoice::getId, Invoice::getInvoiceNo, (a, b) -> a));
        records.forEach(record -> record.setInvoiceNo(invoiceNoMap.get(record.getInvoiceId())));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Reimbursement createReimbursement(Reimbursement reimbursement) {
        if (!StringUtils.hasText(reimbursement.getReimbursementNo())) {
            throw new BusinessException(400, "报销单号不能为空");
        }
        if (this.existsByReimbursementNo(reimbursement.getReimbursementNo())) {
            throw new BusinessException(400, "报销单号已存在: " + reimbursement.getReimbursementNo());
        }
        if (reimbursement.getInvoiceId() != null && invoiceService.getById(reimbursement.getInvoiceId()) == null) {
            throw new BusinessException(400, "关联发票不存在: " + reimbursement.getInvoiceId());
        }

        reimbursement.setStatus(ReimbursementStatus.PENDING.getCode());
        this.save(reimbursement);
        // 生成多级审批任务并通知第一级审批角色
        approvalWorkflowService.initFlow(reimbursement);
        return reimbursement;
    }

    @Override
    public boolean review(Long id, String status, String reviewer) {
        // 兼容旧接口：内部转交审批流，按 ADMIN 越级处理当前步骤
        Reimbursement result = approvalWorkflowService.legacyReview(id, status, reviewer);
        return result != null;
    }

    @Override
    public boolean existsByReimbursementNo(String reimbursementNo) {
        LambdaQueryWrapper<Reimbursement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Reimbursement::getReimbursementNo, reimbursementNo);
        return this.count(wrapper) > 0;
    }
}
