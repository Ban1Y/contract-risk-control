package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.mapper.InvoiceMapper;
import com.contract.riskcontrol.service.InvoiceService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class InvoiceServiceImpl extends ServiceImpl<InvoiceMapper, Invoice> implements InvoiceService {

    @Override
    public Invoice getByInvoiceNo(String invoiceNo) {
        LambdaQueryWrapper<Invoice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Invoice::getInvoiceNo, invoiceNo);
        return this.getOne(wrapper);
    }

    @Override
    public List<Invoice> listBySupplierId(Long supplierId) {
        return baseMapper.selectBySupplierId(supplierId);
    }

    @Override
    public List<Invoice> listByContractId(Long contractId) {
        return baseMapper.selectByContractId(contractId);
    }

    @Override
    public List<Invoice> listByStatus(String status) {
        return baseMapper.selectByStatus(status);
    }

    @Override
    public Page<Invoice> pageList(int pageNum, int pageSize, String invoiceNo, String status, Long supplierId) {
        Page<Invoice> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Invoice> wrapper = new LambdaQueryWrapper<>();
        
        if (StringUtils.hasText(invoiceNo)) {
            wrapper.like(Invoice::getInvoiceNo, invoiceNo);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(Invoice::getStatus, status);
        }
        if (supplierId != null) {
            wrapper.eq(Invoice::getSupplierId, supplierId);
        }
        
        wrapper.orderByDesc(Invoice::getCreatedAt);
        return this.page(page, wrapper);
    }

    @Override
    public boolean updateStatus(Long id, String status) {
        Invoice invoice = this.getById(id);
        if (invoice == null) {
            return false;
        }
        invoice.setStatus(status);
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
