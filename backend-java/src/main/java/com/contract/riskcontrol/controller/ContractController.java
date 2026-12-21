package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.ContractCreateRequest;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.service.ContractService;
import com.contract.riskcontrol.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@Tag(name = "合同管理", description = "合同相关接口")
@RestController
@RequestMapping("/api/contracts")
public class ContractController {

    private final ContractService contractService;
    private final FileStorageService fileStorageService;

    public ContractController(ContractService contractService, FileStorageService fileStorageService) {
        this.contractService = contractService;
        this.fileStorageService = fileStorageService;
    }

    private void fillPresignedUrl(Contract contract) {
        if (contract != null && contract.getFileUrl() != null && !contract.getFileUrl().isEmpty()) {
            String fileUrl = contract.getFileUrl();
            log.info("处理合同文件URL: contractId={}, fileUrl={}", contract.getId(), fileUrl);
            
            String objectName = extractObjectName(fileUrl);
            
            if (objectName != null && !objectName.isEmpty()) {
                try {
                    String presignedUrl = fileStorageService.getFileUrl("contracts", objectName);
                    contract.setPresignedFileUrl(presignedUrl);
                    log.info("生成预签名URL成功: contractId={}, objectName={}, presignedUrl={}", 
                            contract.getId(), objectName, presignedUrl.substring(0, Math.min(100, presignedUrl.length())) + "...");
                } catch (Exception e) {
                    log.error("生成预签名URL失败: contractId={}, objectName={}, error={}", 
                            contract.getId(), objectName, e.getMessage());
                    contract.setPresignedFileUrl(fileUrl);
                }
            } else {
                log.warn("无法从fileUrl提取objectName: contractId={}, fileUrl={}", contract.getId(), fileUrl);
            }
        }
    }
    
    private String extractObjectName(String fileUrl) {
        if (fileUrl == null || fileUrl.isEmpty()) {
            return null;
        }
        
        if (fileUrl.startsWith("http://") || fileUrl.startsWith("https://")) {
            int contractsIndex = fileUrl.indexOf("/contracts/");
            if (contractsIndex != -1) {
                return fileUrl.substring(contractsIndex + "/contracts/".length());
            }
            int lastSlashIndex = fileUrl.lastIndexOf('/');
            if (lastSlashIndex != -1) {
                return fileUrl.substring(lastSlashIndex + 1);
            }
        }
        
        return fileUrl;
    }

    private void fillPresignedUrl(List<Contract> contracts) {
        contracts.forEach(this::fillPresignedUrl);
    }

    private void fillPresignedUrl(Page<Contract> page) {
        page.getRecords().forEach(this::fillPresignedUrl);
    }

    @Operation(summary = "创建合同", description = "创建新合同，可上传PDF文件")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Contract> create(
            @Valid @RequestPart("contract") ContractCreateRequest request,
            @Parameter(description = "合同PDF文件", schema = @Schema(type = "string", format = "binary"))
            @RequestPart(value = "file", required = false) MultipartFile file) {
        
        Contract contract = new Contract();
        BeanUtils.copyProperties(request, contract);
        
        Contract created = contractService.createContract(contract, file);
        return Result.success(created);
    }

    @Operation(summary = "创建合同（带文件上传）", description = "通过表单创建合同并上传PDF文件")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PostMapping(value = "/with-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Contract> createWithFile(
            @Parameter(description = "合同编号") @RequestParam String contractNo,
            @Parameter(description = "合同名称") @RequestParam String contractName,
            @Parameter(description = "供应商ID") @RequestParam Long supplierId,
            @Parameter(description = "合同金额") @RequestParam java.math.BigDecimal contractAmount,
            @Parameter(description = "单次付款上限") @RequestParam(required = false) java.math.BigDecimal singlePaymentLimit,
            @Parameter(description = "签订日期") @RequestParam(required = false) String signDate,
            @Parameter(description = "到期日期") @RequestParam(required = false) String expiryDate,
            @Parameter(description = "合同PDF文件", schema = @Schema(type = "string", format = "binary"))
            @RequestPart(value = "file", required = false) MultipartFile file) {
        
        Contract contract = new Contract();
        contract.setContractNo(contractNo);
        contract.setContractName(contractName);
        contract.setSupplierId(supplierId);
        contract.setContractAmount(contractAmount);
        contract.setSinglePaymentLimit(singlePaymentLimit);
        
        if (signDate != null && !signDate.isEmpty()) {
            contract.setSignDate(java.time.LocalDate.parse(signDate));
        }
        if (expiryDate != null && !expiryDate.isEmpty()) {
            contract.setExpiryDate(java.time.LocalDate.parse(expiryDate));
        }
        
        Contract created = contractService.createContract(contract, file);
        return Result.success(created);
    }

    @Operation(summary = "根据ID查询合同", description = "获取单个合同详情")
    @GetMapping("/{id}")
    public Result<Contract> getById(@PathVariable Long id) {
        Contract contract = contractService.getById(id);
        if (contract == null) {
            return Result.error(404, "合同不存在");
        }
        fillPresignedUrl(contract);
        return Result.success(contract);
    }

    @Operation(summary = "分页查询合同列表", description = "支持按合同编号、名称、供应商、状态筛选，并支持白名单字段排序")
    @GetMapping
    public Result<Page<Contract>> pageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "合同编号") @RequestParam(required = false) String contractNo,
            @Parameter(description = "合同名称") @RequestParam(required = false) String contractName,
            @Parameter(description = "供应商ID") @RequestParam(required = false) Long supplierId,
            @Parameter(description = "状态: 1-生效, 0-失效") @RequestParam(required = false) Integer status,
            @Parameter(description = "排序字段白名单: contractNo/contractAmount/signDate/expiryDate/createdAt")
            @RequestParam(required = false) String sortField,
            @Parameter(description = "排序方向: asc/desc") @RequestParam(required = false) String sortOrder) {
        
        Page<Contract> page = contractService.pageList(
                pageNum, pageSize, contractNo, contractName, supplierId, status, sortField, sortOrder);
        fillPresignedUrl(page);
        return Result.success(page);
    }

    @Operation(summary = "根据供应商查询合同", description = "获取指定供应商的所有合同")
    @GetMapping("/supplier/{supplierId}")
    public Result<List<Contract>> listBySupplierId(@PathVariable Long supplierId) {
        List<Contract> list = contractService.listBySupplierId(supplierId);
        fillPresignedUrl(list);
        return Result.success(list);
    }

    @Operation(summary = "查询有效合同", description = "获取所有未过期的有效合同")
    @GetMapping("/active")
    public Result<List<Contract>> listActiveContracts() {
        List<Contract> list = contractService.listActiveContracts();
        fillPresignedUrl(list);
        return Result.success(list);
    }

    @Operation(summary = "查询过期合同", description = "获取所有已过期的合同")
    @GetMapping("/expired")
    public Result<List<Contract>> listExpiredContracts() {
        List<Contract> list = contractService.listExpiredContracts();
        fillPresignedUrl(list);
        return Result.success(list);
    }

    @Operation(summary = "更新合同", description = "编辑合同信息，可选替换合同PDF文件")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Contract> update(
            @PathVariable Long id,
            @Valid @RequestPart("contract") ContractCreateRequest request,
            @Parameter(description = "合同PDF文件", schema = @Schema(type = "string", format = "binary"))
            @RequestPart(value = "file", required = false) MultipartFile file) {

        Contract contract = new Contract();
        BeanUtils.copyProperties(request, contract);
        Contract updated = contractService.updateContractWithFile(id, contract, file);
        return Result.success(updated);
    }

    @Operation(summary = "更新合同状态", description = "启用或禁用合同")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(
            @PathVariable Long id,
            @Parameter(description = "状态: 1-生效, 0-失效") @RequestParam Integer status) {
        
        boolean success = contractService.updateStatus(id, status);
        if (success) {
            return Result.success();
        }
        return Result.error("更新状态失败");
    }

    @Operation(summary = "删除合同", description = "逻辑删除合同")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        boolean success = contractService.deleteContract(id);
        if (success) {
            return Result.success();
        }
        return Result.error("删除失败");
    }
}
