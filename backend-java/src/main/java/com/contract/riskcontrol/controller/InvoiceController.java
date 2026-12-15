package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.InvoiceCreateRequest;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "发票管理", description = "发票相关接口")
@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @Operation(summary = "创建发票", description = "录入新发票信息")
    @PostMapping
    public Result<Invoice> create(@Valid @RequestBody InvoiceCreateRequest request) {
        Invoice invoice = new Invoice();
        BeanUtils.copyProperties(request, invoice);
        invoice.setTotalAmount(request.getAmount().add(request.getTaxAmount()));
        
        boolean success = invoiceService.createInvoice(invoice);
        if (success) {
            return Result.success(invoice);
        }
        return Result.error("创建发票失败");
    }

    @Operation(summary = "根据ID查询发票", description = "获取单个发票详情")
    @GetMapping("/{id}")
    public Result<Invoice> getById(@PathVariable Long id) {
        Invoice invoice = invoiceService.getById(id);
        if (invoice == null) {
            return Result.error(404, "发票不存在");
        }
        return Result.success(invoice);
    }

    @Operation(summary = "分页查询发票列表", description = "支持按发票号、状态、供应商筛选")
    @GetMapping
    public Result<Page<Invoice>> pageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "发票号") @RequestParam(required = false) String invoiceNo,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "供应商ID") @RequestParam(required = false) Long supplierId) {
        
        Page<Invoice> page = invoiceService.pageList(pageNum, pageSize, invoiceNo, status, supplierId);
        return Result.success(page);
    }

    @Operation(summary = "根据供应商查询发票", description = "获取指定供应商的所有发票")
    @GetMapping("/supplier/{supplierId}")
    public Result<List<Invoice>> listBySupplierId(@PathVariable Long supplierId) {
        List<Invoice> list = invoiceService.listBySupplierId(supplierId);
        return Result.success(list);
    }

    @Operation(summary = "根据合同查询发票", description = "获取指定合同关联的所有发票")
    @GetMapping("/contract/{contractId}")
    public Result<List<Invoice>> listByContractId(@PathVariable Long contractId) {
        List<Invoice> list = invoiceService.listByContractId(contractId);
        return Result.success(list);
    }

    @Operation(summary = "更新发票状态", description = "修改发票审核状态")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(
            @PathVariable Long id,
            @Parameter(description = "状态: PENDING/APPROVED/REJECTED") @RequestParam String status) {
        
        boolean success = invoiceService.updateStatus(id, status);
        if (success) {
            return Result.success();
        }
        return Result.error("更新状态失败");
    }

    @Operation(summary = "删除发票", description = "逻辑删除发票")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        boolean success = invoiceService.removeById(id);
        if (success) {
            return Result.success();
        }
        return Result.error("删除失败");
    }
}
