package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.Supplier;
import com.contract.riskcontrol.mapper.SupplierMapper;
import com.contract.riskcontrol.service.SupplierService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Slf4j
@Service
public class SupplierServiceImpl extends ServiceImpl<SupplierMapper, Supplier> implements SupplierService {

    @Override
    public Supplier getBySupplierName(String supplierName) {
        LambdaQueryWrapper<Supplier> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Supplier::getSupplierName, supplierName);
        return this.getOne(wrapper);
    }

    @Override
    public List<Supplier> listActiveSuppliers() {
        LambdaQueryWrapper<Supplier> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Supplier::getStatus, 1)
               .orderByDesc(Supplier::getCreatedAt);
        return this.list(wrapper);
    }

    @Override
    public Page<Supplier> pageList(int pageNum, int pageSize, String supplierName, Integer status) {
        Page<Supplier> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Supplier> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(supplierName)) {
            wrapper.like(Supplier::getSupplierName, supplierName);
        }
        if (status != null) {
            wrapper.eq(Supplier::getStatus, status);
        }

        wrapper.orderByDesc(Supplier::getCreatedAt);
        return this.page(page, wrapper);
    }

    @Override
    public boolean updateStatus(Long id, Integer status) {
        Supplier supplier = this.getById(id);
        if (supplier == null) {
            return false;
        }
        supplier.setStatus(status);
        return this.updateById(supplier);
    }

    @Override
    public boolean existsBySupplierName(String supplierName) {
        LambdaQueryWrapper<Supplier> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Supplier::getSupplierName, supplierName);
        return this.count(wrapper) > 0;
    }
}
