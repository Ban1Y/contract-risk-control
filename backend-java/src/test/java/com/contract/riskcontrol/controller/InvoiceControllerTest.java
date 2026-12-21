package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.service.InvoiceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("发票Controller集成测试")
class InvoiceControllerTest {

    private MockMvc mockMvc;

    @Mock
    private InvoiceService invoiceService;

    @InjectMocks
    private InvoiceController invoiceController;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(invoiceController).build();
    }

    @Test
    @DisplayName("分页查询发票列表 - 成功")
    void testPageListInvoices() throws Exception {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("INV-2024-001");
        invoice.setSupplierId(1L);
        invoice.setContractId(1L);
        invoice.setAmount(new BigDecimal("45000.00"));
        invoice.setTaxAmount(new BigDecimal("5850.00"));
        invoice.setTotalAmount(new BigDecimal("50850.00"));
        invoice.setInvoiceDate(LocalDate.of(2024, 1, 15));
        invoice.setStatus("PENDING");

        Page<Invoice> mockPage = new Page<>(1, 10);
        mockPage.setRecords(Arrays.asList(invoice));
        mockPage.setTotal(1);

        when(invoiceService.pageList(anyInt(), anyInt(), any(), any(), any(), any(), any(), any()))
                .thenReturn(mockPage);

        mockMvc.perform(get("/api/invoices")
                        .param("pageNum", "1")
                        .param("pageSize", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.records[0].invoiceNo").value("INV-2024-001"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("创建发票 - 成功")
    void testCreateInvoice() throws Exception {
        when(invoiceService.createInvoice(any(Invoice.class))).thenReturn(true);

        String requestBody = """
                {
                    "invoiceNo": "INV-2024-NEW",
                    "supplierId": 1,
                    "contractId": 1,
                    "amount": 45000.00,
                    "taxAmount": 5850.00,
                    "invoiceDate": "2024-06-01",
                    "invoiceType": "增值税专用发票"
                }
                """;

        mockMvc.perform(post("/api/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.invoiceNo").value("INV-2024-NEW"))
                .andExpect(jsonPath("$.data.totalAmount").value(50850.00));
    }
}
