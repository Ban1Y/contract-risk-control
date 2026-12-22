package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.InvoiceCreateRequest;
import com.contract.riskcontrol.dto.InvoiceOcrResult;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.service.InvoiceOcrService;
import com.contract.riskcontrol.service.InvoiceService;
import com.contract.riskcontrol.util.UploadValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Tag(name = "发票管理", description = "发票相关接口")
@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final InvoiceOcrService invoiceOcrService;

    public InvoiceController(InvoiceService invoiceService, InvoiceOcrService invoiceOcrService) {
        this.invoiceService = invoiceService;
        this.invoiceOcrService = invoiceOcrService;
    }

    @Operation(summary = "发票 OCR 识别", description = "上传发票 PDF 或图片，调用 AI 服务抽取发票号码、日期、金额、税额与销售方信息用于预填表单")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PostMapping(value = "/ocr", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<InvoiceOcrResult> ocrInvoice(
            @Parameter(description = "发票 PDF/PNG/JPG 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestPart("file") MultipartFile file) {
        UploadValidator.validateGeneric(file);
        return Result.success(invoiceOcrService.recognize(file));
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

    @Operation(summary = "分页查询发票列表", description = "支持按发票号、状态、类型、供应商筛选，并支持白名单字段排序")
    @GetMapping
    public Result<Page<Invoice>> pageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "发票号") @RequestParam(required = false) String invoiceNo,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "供应商ID") @RequestParam(required = false) Long supplierId,
            @Parameter(description = "发票类型") @RequestParam(required = false) String invoiceType,
            @Parameter(description = "排序字段白名单: invoiceNo/amount/totalAmount/status/createdAt")
            @RequestParam(required = false) String sortField,
            @Parameter(description = "排序方向: asc/desc") @RequestParam(required = false) String sortOrder) {
        
        Page<Invoice> page = invoiceService.pageList(
                pageNum, pageSize, invoiceNo, status, supplierId, invoiceType, sortField, sortOrder);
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

    @Operation(summary = "更新发票状态", description = "审核通过或拒绝；拒绝时必须填写原因")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(
            @PathVariable Long id,
            @Parameter(description = "状态: PENDING/APPROVED/REJECTED") @RequestParam String status,
            @Parameter(description = "拒绝原因，拒绝时必填") @RequestParam(required = false) String rejectReason,
            org.springframework.security.core.Authentication authentication) {

        String reviewer = authentication != null ? authentication.getName() : null;
        boolean success = invoiceService.reviewInvoice(id, status, rejectReason, reviewer);
        if (success) {
            return Result.success();
        }
        return Result.error("更新状态失败");
    }

    @Operation(summary = "删除发票", description = "逻辑删除发票")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        boolean success = invoiceService.removeById(id);
        if (success) {
            return Result.success();
        }
        return Result.error("删除失败");
    }
}
