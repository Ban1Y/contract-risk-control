package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.entity.Supplier;

import java.util.List;

public interface SupplierService extends IService<Supplier> {

    Supplier getBySupplierName(String supplierName);

    List<Supplier> listActiveSuppliers();

    Page<Supplier> pageList(int pageNum, int pageSize, String supplierName, Integer status);

    boolean updateStatus(Long id, Integer status);

    boolean existsBySupplierName(String supplierName);
}
