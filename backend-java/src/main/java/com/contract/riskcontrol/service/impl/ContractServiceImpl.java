package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.mapper.ContractMapper;
import com.contract.riskcontrol.service.ContractService;
import com.contract.riskcontrol.service.FileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@Service
public class ContractServiceImpl extends ServiceImpl<ContractMapper, Contract> implements ContractService {

    private final FileStorageService fileStorageService;

    public ContractServiceImpl(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @Override
    public Contract getByContractNo(String contractNo) {
        LambdaQueryWrapper<Contract> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Contract::getContractNo, contractNo);
        return this.getOne(wrapper);
    }

    @Override
    public List<Contract> listBySupplierId(Long supplierId) {
        return baseMapper.selectBySupplierId(supplierId);
    }

    @Override
    public List<Contract> listActiveContracts() {
        return baseMapper.selectActiveContracts();
    }

    @Override
    public List<Contract> listExpiredContracts() {
        return baseMapper.selectExpiredContracts();
    }

    @Override
    public Page<Contract> pageList(int pageNum, int pageSize, String contractNo, String contractName, Long supplierId) {
        Page<Contract> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Contract> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(contractNo)) {
            wrapper.like(Contract::getContractNo, contractNo);
        }
        if (StringUtils.hasText(contractName)) {
            wrapper.like(Contract::getContractName, contractName);
        }
        if (supplierId != null) {
            wrapper.eq(Contract::getSupplierId, supplierId);
        }

        wrapper.orderByDesc(Contract::getCreatedAt);
        return this.page(page, wrapper);
    }

    @Override
    public Contract createContract(Contract contract, MultipartFile file) {
        if (this.existsByContractNo(contract.getContractNo())) {
            throw new RuntimeException("合同编号已存在: " + contract.getContractNo());
        }

        if (file != null && !file.isEmpty()) {
            String objectName = fileStorageService.uploadFile(file, "contracts");
            String md5 = fileStorageService.calculateMd5(file);

            contract.setFileUrl(objectName);
            contract.setFileMd5(md5);
        }

        contract.setStatus(1);
        this.save(contract);
        log.info("合同创建成功: contractNo={}", contract.getContractNo());
        return contract;
    }

    @Override
    public Contract updateContractWithFile(Long id, Contract contract, MultipartFile file) {
        Contract existing = this.getById(id);
        if (existing == null) {
            throw new RuntimeException("合同不存在: " + id);
        }

        if (file != null && !file.isEmpty()) {
            String objectName = fileStorageService.uploadFile(file, "contracts");
            String md5 = fileStorageService.calculateMd5(file);

            contract.setFileUrl(objectName);
            contract.setFileMd5(md5);
        }

        contract.setId(id);
        this.updateById(contract);
        log.info("合同更新成功: id={}", id);
        return contract;
    }

    @Override
    public boolean updateStatus(Long id, Integer status) {
        Contract contract = this.getById(id);
        if (contract == null) {
            return false;
        }
        contract.setStatus(status);
        return this.updateById(contract);
    }

    @Override
    public boolean existsByContractNo(String contractNo) {
        LambdaQueryWrapper<Contract> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Contract::getContractNo, contractNo);
        return this.count(wrapper) > 0;
    }
}
