package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.entity.Reimbursement;
import com.contract.riskcontrol.enums.ReimbursementStatus;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.mapper.ReimbursementMapper;
import com.contract.riskcontrol.service.InvoiceService;
import com.contract.riskcontrol.service.ReimbursementService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ReimbursementServiceImpl extends ServiceImpl<ReimbursementMapper, Reimbursement>
        implements ReimbursementService {

    private static final Set<String> ALLOWED_STATUS = Set.of(
            ReimbursementStatus.PENDING.getCode(),
            ReimbursementStatus.APPROVED.getCode(),
            ReimbursementStatus.REJECTED.getCode()
    );

    private final InvoiceService invoiceService;

    public ReimbursementServiceImpl(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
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
        return reimbursement;
    }

    @Override
    public boolean review(Long id, String status, String reviewer) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!ALLOWED_STATUS.contains(normalized)) {
            throw new BusinessException(400, "非法的报销单状态: " + status);
        }

        Reimbursement reimbursement = this.getById(id);
        if (reimbursement == null) {
            return false;
        }

        reimbursement.setStatus(normalized);
        reimbursement.setApprovedBy(reviewer);
        reimbursement.setApprovedAt(LocalDateTime.now());
        return this.updateById(reimbursement);
    }

    @Override
    public boolean existsByReimbursementNo(String reimbursementNo) {
        LambdaQueryWrapper<Reimbursement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Reimbursement::getReimbursementNo, reimbursementNo);
        return this.count(wrapper) > 0;
    }
}
