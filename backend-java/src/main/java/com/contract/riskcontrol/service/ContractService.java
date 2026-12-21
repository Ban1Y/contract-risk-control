package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.entity.Contract;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ContractService extends IService<Contract> {

    Contract getByContractNo(String contractNo);

    List<Contract> listBySupplierId(Long supplierId);

    List<Contract> listActiveContracts();

    List<Contract> listExpiredContracts();

    Page<Contract> pageList(int pageNum, int pageSize, String contractNo, String contractName, Long supplierId,
                            Integer status, String sortField, String sortOrder);

    Contract createContract(Contract contract, MultipartFile file);

    Contract updateContractWithFile(Long id, Contract contract, MultipartFile file);

    boolean updateStatus(Long id, Integer status);

    /**
     * 逻辑删除合同，并清理 MinIO 中的合同文件，避免留下可访问的孤儿对象。
     */
    boolean deleteContract(Long id);

    boolean existsByContractNo(String contractNo);
}
