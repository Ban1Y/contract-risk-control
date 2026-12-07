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

    Page<Contract> pageList(int pageNum, int pageSize, String contractNo, String contractName, Long supplierId);

    Contract createContract(Contract contract, MultipartFile file);

    Contract updateContractWithFile(Long id, Contract contract, MultipartFile file);

    boolean updateStatus(Long id, Integer status);

    boolean existsByContractNo(String contractNo);
}
