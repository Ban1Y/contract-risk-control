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

    Page<Invoice> pageList(int pageNum, int pageSize, String invoiceNo, String status, Long supplierId,
                           String invoiceType, String sortField, String sortOrder);

    boolean updateStatus(Long id, String status);

    /**
     * 审核发票：通过或拒绝，记录审核人与审核时间，拒绝时必须给出原因。
     */
    boolean reviewInvoice(Long id, String status, String rejectReason, String reviewer);

    boolean createInvoice(Invoice invoice);

    boolean existsByInvoiceNo(String invoiceNo);
}
