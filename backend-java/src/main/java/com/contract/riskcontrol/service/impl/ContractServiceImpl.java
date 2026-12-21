package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.entity.Supplier;
import com.contract.riskcontrol.mapper.ContractMapper;
import com.contract.riskcontrol.service.ContractService;
import com.contract.riskcontrol.service.FileStorageService;
import com.contract.riskcontrol.service.SupplierService;
import com.contract.riskcontrol.util.UploadValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ContractServiceImpl extends ServiceImpl<ContractMapper, Contract> implements ContractService {

    /** 允许排序的字段白名单，防止前端传入任意列名 */
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("contractNo", "contractAmount", "signDate", "expiryDate", "createdAt");

    private static final String CONTRACT_BUCKET = "contracts";

    private final FileStorageService fileStorageService;
    private final SupplierService supplierService;

    public ContractServiceImpl(FileStorageService fileStorageService, SupplierService supplierService) {
        this.fileStorageService = fileStorageService;
        this.supplierService = supplierService;
    }

    @Override
    public Contract getByContractNo(String contractNo) {
        LambdaQueryWrapper<Contract> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Contract::getContractNo, contractNo);
        return this.getOne(wrapper);
    }

    @Override
    public List<Contract> listBySupplierId(Long supplierId) {
        List<Contract> contracts = baseMapper.selectBySupplierId(supplierId);
        fillSupplierNames(contracts);
        return contracts;
    }

    @Override
    public List<Contract> listActiveContracts() {
        List<Contract> contracts = baseMapper.selectActiveContracts();
        fillSupplierNames(contracts);
        return contracts;
    }

    @Override
    public List<Contract> listExpiredContracts() {
        List<Contract> contracts = baseMapper.selectExpiredContracts();
        fillSupplierNames(contracts);
        return contracts;
    }

    @Override
    public Page<Contract> pageList(int pageNum, int pageSize, String contractNo, String contractName, Long supplierId,
                                   Integer status, String sortField, String sortOrder) {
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
        if (status != null) {
            wrapper.eq(Contract::getStatus, status);
        }

        applySort(wrapper, sortField, sortOrder);
        Page<Contract> result = this.page(page, wrapper);
        fillSupplierNames(result.getRecords());
        return result;
    }

    private void applySort(LambdaQueryWrapper<Contract> wrapper, String sortField, String sortOrder) {
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        String field = sortField == null ? "" : sortField;
        if (!SORTABLE_FIELDS.contains(field)) {
            wrapper.orderByDesc(Contract::getCreatedAt);
            return;
        }
        switch (field) {
            case "contractNo" -> wrapper.orderBy(true, asc, Contract::getContractNo);
            case "contractAmount" -> wrapper.orderBy(true, asc, Contract::getContractAmount);
            case "signDate" -> wrapper.orderBy(true, asc, Contract::getSignDate);
            case "expiryDate" -> wrapper.orderBy(true, asc, Contract::getExpiryDate);
            default -> wrapper.orderBy(true, asc, Contract::getCreatedAt);
        }
    }

    private void fillSupplierNames(List<Contract> contracts) {
        if (contracts == null || contracts.isEmpty()) {
            return;
        }
        Set<Long> supplierIds = contracts.stream()
                .map(Contract::getSupplierId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (supplierIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = supplierService.listByIds(supplierIds).stream()
                .collect(Collectors.toMap(Supplier::getId, Supplier::getSupplierName, (a, b) -> a));
        contracts.forEach(contract -> contract.setSupplierName(nameMap.get(contract.getSupplierId())));
    }

    @Override
    public Contract createContract(Contract contract, MultipartFile file) {
        if (this.existsByContractNo(contract.getContractNo())) {
            throw new RuntimeException("合同编号已存在: " + contract.getContractNo());
        }

        if (file != null && !file.isEmpty()) {
            UploadValidator.validateContract(file);
            String md5 = fileStorageService.calculateMd5(file);
            if (this.existsByFileMd5(md5, null)) {
                throw new RuntimeException("该合同文件已存在（MD5 重复），请勿重复上传");
            }
            String objectName = fileStorageService.uploadFile(file, "contracts");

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

        String oldObjectName = toObjectName(existing.getFileUrl());
        boolean fileReplaced = false;

        if (file != null && !file.isEmpty()) {
            UploadValidator.validateContract(file);
            String md5 = fileStorageService.calculateMd5(file);
            if (this.existsByFileMd5(md5, id)) {
                throw new RuntimeException("该合同文件已存在（MD5 重复），请勿重复上传");
            }
            String objectName = fileStorageService.uploadFile(file, "contracts");

            contract.setFileUrl(objectName);
            contract.setFileMd5(md5);
            fileReplaced = true;
        }

        contract.setId(id);
        this.updateById(contract);

        // 替换文件后清理旧对象，避免旧合同仍可通过历史预签名地址访问
        if (fileReplaced && oldObjectName != null && !oldObjectName.equals(contract.getFileUrl())) {
            deleteObjectQuietly(oldObjectName);
        }

        log.info("合同更新成功: id={}, fileReplaced={}", id, fileReplaced);
        return contract;
    }

    @Override
    public boolean deleteContract(Long id) {
        Contract existing = this.getById(id);
        if (existing == null) {
            return false;
        }

        boolean removed = this.removeById(id);
        if (removed) {
            deleteObjectQuietly(toObjectName(existing.getFileUrl()));
        }
        return removed;
    }

    private void deleteObjectQuietly(String objectName) {
        if (!StringUtils.hasText(objectName)) {
            return;
        }
        try {
            fileStorageService.deleteFile(CONTRACT_BUCKET, objectName);
        } catch (Exception e) {
            log.warn("合同文件清理失败，需人工处理: object={}, error={}", objectName, e.getMessage());
        }
    }

    private String toObjectName(String fileUrl) {
        if (!StringUtils.hasText(fileUrl)) {
            return null;
        }
        String path = fileUrl;
        int queryIndex = path.indexOf('?');
        if (queryIndex >= 0) {
            path = path.substring(0, queryIndex);
        }
        int bucketIndex = path.indexOf("/" + CONTRACT_BUCKET + "/");
        if (bucketIndex >= 0) {
            return path.substring(bucketIndex + CONTRACT_BUCKET.length() + 2);
        }
        if (path.startsWith(CONTRACT_BUCKET + "/")) {
            return path.substring(CONTRACT_BUCKET.length() + 1);
        }
        return path;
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

    /**
     * 判断是否已有其他合同使用同一文件（MD5 相同），用于阻止重复上传。
     */
    private boolean existsByFileMd5(String md5, Long excludeId) {
        if (!StringUtils.hasText(md5)) {
            return false;
        }
        LambdaQueryWrapper<Contract> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Contract::getFileMd5, md5);
        if (excludeId != null) {
            wrapper.ne(Contract::getId, excludeId);
        }
        return this.count(wrapper) > 0;
    }
}
