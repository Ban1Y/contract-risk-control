package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.entity.Invoice;

import java.util.List;

public interface InvoiceService extends IService<Invoice> {

    Invoice getByInvoiceNo(String invoiceNo);

    List<Invoice> listBySupplierId(Long supplierId);

    List<Invoice> listByContractId(Long contractId);

    List<Invoice> listByStatus(String status);

    Page<Invoice> pageList(int pageNum, int pageSize, String invoiceNo, String status, Long supplierId);

    boolean updateStatus(Long id, String status);

    boolean createInvoice(Invoice invoice);

    boolean existsByInvoiceNo(String invoiceNo);
}
