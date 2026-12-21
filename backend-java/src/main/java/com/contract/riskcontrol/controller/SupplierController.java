package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.entity.Supplier;
import com.contract.riskcontrol.service.SupplierService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "供应商管理", description = "供应商相关接口")
@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @Operation(summary = "查询所有有效供应商", description = "获取所有状态为启用的供应商列表")
    @GetMapping("/active")
    public Result<List<Supplier>> listActiveSuppliers() {
        List<Supplier> list = supplierService.listActiveSuppliers();
        return Result.success(list);
    }

    @Operation(summary = "分页查询供应商列表", description = "支持按名称、状态筛选")
    @GetMapping
    public Result<Page<Supplier>> pageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "供应商名称") @RequestParam(required = false) String supplierName,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        
        Page<Supplier> page = supplierService.pageList(pageNum, pageSize, supplierName, status);
        return Result.success(page);
    }

    @Operation(summary = "根据ID查询供应商", description = "获取单个供应商详情")
    @GetMapping("/{id}")
    public Result<Supplier> getById(@PathVariable Long id) {
        Supplier supplier = supplierService.getById(id);
        if (supplier == null) {
            return Result.error(404, "供应商不存在");
        }
        return Result.success(supplier);
    }

    @Operation(summary = "创建供应商", description = "新增供应商信息")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PostMapping
    public Result<Supplier> create(@RequestBody Supplier supplier) {
        if (supplierService.existsBySupplierName(supplier.getSupplierName())) {
            return Result.error("供应商名称已存在");
        }
        supplier.setStatus(1);
        supplierService.save(supplier);
        return Result.success(supplier);
    }

    @Operation(summary = "更新供应商", description = "修改供应商信息")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PutMapping("/{id}")
    public Result<Supplier> update(@PathVariable Long id, @RequestBody Supplier supplier) {
        Supplier existing = supplierService.getById(id);
        if (existing == null) {
            return Result.error(404, "供应商不存在");
        }
        supplier.setId(id);
        supplierService.updateById(supplier);
        return Result.success(supplier);
    }

    @Operation(summary = "更新供应商状态", description = "启用或禁用供应商")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(
            @PathVariable Long id,
            @Parameter(description = "状态: 1-启用, 0-禁用") @RequestParam Integer status) {
        
        boolean success = supplierService.updateStatus(id, status);
        if (success) {
            return Result.success();
        }
        return Result.error("更新状态失败");
    }

    @Operation(summary = "删除供应商", description = "逻辑删除供应商")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        boolean success = supplierService.removeById(id);
        if (success) {
            return Result.success();
        }
        return Result.error("删除失败");
    }
}
