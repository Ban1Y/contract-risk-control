package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.service.ContractService;
import com.contract.riskcontrol.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;

import static org.mockito.ArgumentMatchers.*;
import org.mockito.Mockito;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("合同Controller集成测试")
class ContractControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ContractService contractService;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private ContractController contractController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(contractController).build();
    }

    @Test
    @DisplayName("分页查询合同列表 - 成功")
    void testPageListContracts() throws Exception {
        Contract contract = new Contract();
        contract.setId(1L);
        contract.setContractNo("CT-2024-001");
        contract.setContractName("采购服务合同");
        contract.setSupplierId(1L);
        contract.setContractAmount(new BigDecimal("500000.00"));
        contract.setSinglePaymentLimit(new BigDecimal("50000.00"));
        contract.setSignDate(LocalDate.of(2024, 3, 1));
        contract.setExpiryDate(LocalDate.of(2025, 2, 28));
        contract.setStatus(1);

        Page<Contract> mockPage = new Page<>(1, 10);
        mockPage.setRecords(Arrays.asList(contract));
        mockPage.setTotal(1);

        Mockito.when(contractService.pageList(anyInt(), anyInt(), any(), any(), any(), any(), any(), any()))
                .thenReturn(mockPage);

        mockMvc.perform(get("/api/contracts")
                        .param("pageNum", "1")
                        .param("pageSize", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.records[0].contractNo").value("CT-2024-001"))
                .andExpect(jsonPath("$.data.records[0].contractName").value("采购服务合同"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("根据ID查询合同 - 不存在")
    void testGetContractByIdNotFound() throws Exception {
        Mockito.when(contractService.getById(999L)).thenReturn(null);

        mockMvc.perform(get("/api/contracts/999")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("合同不存在"));
    }
}
