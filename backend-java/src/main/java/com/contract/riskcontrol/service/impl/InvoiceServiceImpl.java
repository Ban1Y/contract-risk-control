package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.entity.Supplier;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.mapper.InvoiceMapper;
import com.contract.riskcontrol.service.InvoiceService;
import com.contract.riskcontrol.service.SupplierService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class InvoiceServiceImpl extends ServiceImpl<InvoiceMapper, Invoice> implements InvoiceService {

    private static final Set<String> ALLOWED_STATUS = Set.of("PENDING", "APPROVED", "REJECTED");

    /** 允许排序的字段白名单，防止前端传入任意列名 */
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("invoiceNo", "amount", "totalAmount", "status", "createdAt");

    private final SupplierService supplierService;

    public InvoiceServiceImpl(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @Override
    public Invoice getByInvoiceNo(String invoiceNo) {
        LambdaQueryWrapper<Invoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Invoice::getInvoiceNo, invoiceNo);
        return this.getOne(wrapper);
    }

    @Override
    public List<Invoice> listBySupplierId(Long supplierId) {
        List<Invoice> invoices = baseMapper.selectBySupplierId(supplierId);
        fillSupplierNames(invoices);
        return invoices;
    }

    @Override
    public List<Invoice> listByContractId(Long contractId) {
        List<Invoice> invoices = baseMapper.selectByContractId(contractId);
        fillSupplierNames(invoices);
        return invoices;
    }

    @Override
    public List<Invoice> listByStatus(String status) {
        List<Invoice> invoices = baseMapper.selectByStatus(status);
        fillSupplierNames(invoices);
        return invoices;
    }

    @Override
    public Page<Invoice> pageList(int pageNum, int pageSize, String invoiceNo, String status, Long supplierId,
                                  String invoiceType, String sortField, String sortOrder) {
        Page<Invoice> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Invoice> wrapper = new LambdaQueryWrapper<>();
        
        if (StringUtils.hasText(invoiceNo)) {
            wrapper.like(Invoice::getInvoiceNo, invoiceNo);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(Invoice::getStatus, status);
        }
        if (StringUtils.hasText(invoiceType)) {
            wrapper.eq(Invoice::getInvoiceType, invoiceType);
        }
        if (supplierId != null) {
            wrapper.eq(Invoice::getSupplierId, supplierId);
        }
        
        applySort(wrapper, sortField, sortOrder);
        Page<Invoice> result = this.page(page, wrapper);
        fillSupplierNames(result.getRecords());
        return result;
    }

    private void applySort(LambdaQueryWrapper<Invoice> wrapper, String sortField, String sortOrder) {
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        String field = sortField == null ? "" : sortField;
        if (!SORTABLE_FIELDS.contains(field)) {
            wrapper.orderByDesc(Invoice::getCreatedAt);
            return;
        }
        switch (field) {
            case "invoiceNo" -> wrapper.orderBy(true, asc, Invoice::getInvoiceNo);
            case "amount" -> wrapper.orderBy(true, asc, Invoice::getAmount);
            case "totalAmount" -> wrapper.orderBy(true, asc, Invoice::getTotalAmount);
            case "status" -> wrapper.orderBy(true, asc, Invoice::getStatus);
            default -> wrapper.orderBy(true, asc, Invoice::getCreatedAt);
        }
    }

    private void fillSupplierNames(List<Invoice> invoices) {
        if (invoices == null || invoices.isEmpty()) {
            return;
        }
        Set<Long> supplierIds = invoices.stream()
                .map(Invoice::getSupplierId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (supplierIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = supplierService.listByIds(supplierIds).stream()
                .collect(Collectors.toMap(Supplier::getId, Supplier::getSupplierName, (a, b) -> a));
        invoices.forEach(invoice -> invoice.setSupplierName(nameMap.get(invoice.getSupplierId())));
    }

    @Override
    public boolean updateStatus(Long id, String status) {
        return reviewInvoice(id, status, null, null);
    }

    @Override
    public boolean reviewInvoice(Long id, String status, String rejectReason, String reviewer) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!ALLOWED_STATUS.contains(normalized)) {
            throw new BusinessException(400, "非法的发票状态: " + status);
        }

        Invoice invoice = this.getById(id);
        if (invoice == null) {
            return false;
        }

        if ("REJECTED".equals(normalized) && !StringUtils.hasText(rejectReason)) {
            throw new BusinessException(400, "拒绝发票时必须填写拒绝原因");
        }

        invoice.setStatus(normalized);
        invoice.setRejectReason("REJECTED".equals(normalized) ? rejectReason.trim() : null);
        invoice.setReviewedBy(reviewer);
        invoice.setReviewedAt(LocalDateTime.now());
        return this.updateById(invoice);
    }

    @Override
    public boolean createInvoice(Invoice invoice) {
        if (this.existsByInvoiceNo(invoice.getInvoiceNo())) {
            throw new RuntimeException("发票号码已存在: " + invoice.getInvoiceNo());
        }
        invoice.setStatus("PENDING");
        return this.save(invoice);
    }

    @Override
    public boolean existsByInvoiceNo(String invoiceNo) {
        LambdaQueryWrapper<Invoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Invoice::getInvoiceNo, invoiceNo);
        return this.count(wrapper) > 0;
    }
}
