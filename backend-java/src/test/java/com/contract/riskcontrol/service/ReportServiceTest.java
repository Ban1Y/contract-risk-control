package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.RiskRecordVO;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.entity.Reimbursement;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.service.impl.ReportServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("报表导出服务测试：CSV 表头、转义与防公式注入")
class ReportServiceTest {

    @Mock
    private InvoiceService invoiceService;

    @Mock
    private ContractService contractService;

    @Mock
    private ReimbursementService reimbursementService;

    @Mock
    private RiskRecordService riskRecordService;

    private ReportServiceImpl reportService;

    @BeforeEach
    void setUp() {
        reportService = new ReportServiceImpl(invoiceService, contractService, reimbursementService, riskRecordService);
    }

    private String export(String type, String status) {
        return new String(reportService.exportCsv(type, status), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("发票报表：UTF-8 BOM、表头与行数据、逗号转义、公式注入防护")
    void exportInvoicesCsv() {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNo("INV-001");
        invoice.setSupplierName("示例,供应商");
        invoice.setInvoiceType("SPECIAL");
        invoice.setAmount(new BigDecimal("1000.00"));
        invoice.setTaxAmount(new BigDecimal("130.00"));
        invoice.setTotalAmount(new BigDecimal("1130.00"));
        invoice.setStatus("APPROVED");
        invoice.setRejectReason("=SUM(A1:A2)");
        invoice.setReviewedBy("finance");
        invoice.setReviewedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        invoice.setCreatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));

        Page<Invoice> page = new Page<>(1, 5000);
        page.setRecords(List.of(invoice));
        when(invoiceService.pageList(anyInt(), anyInt(), any(), any(), any(), any(), any(), any())).thenReturn(page);

        String csv = export("invoices", "APPROVED");

        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("发票号码,供应商,发票类型"));
        assertTrue(csv.contains("INV-001,\"示例,供应商\",SPECIAL,1000.00,130.00,1130.00"));
        // 以 = 开头的文本前加单引号，避免被 Excel 当作公式执行
        assertTrue(csv.contains("'=SUM(A1:A2)"));
        assertTrue(csv.contains("2026-12-01 10:00:00"));
    }

    @Test
    @DisplayName("合同 / 报销 / 风控记录报表均可导出")
    void exportOtherReports() {
        Contract contract = new Contract();
        contract.setContractNo("CT-001");
        contract.setContractName("采购合同");
        contract.setSupplierName("供应商A");
        contract.setContractAmount(new BigDecimal("100000.00"));
        contract.setSinglePaymentLimit(new BigDecimal("50000.00"));
        contract.setStatus(1);
        Page<Contract> contractPage = new Page<>(1, 5000);
        contractPage.setRecords(List.of(contract));
        when(contractService.pageList(anyInt(), anyInt(), any(), any(), any(), any(), any(), any()))
                .thenReturn(contractPage);

        Reimbursement reimbursement = new Reimbursement();
        reimbursement.setReimbursementNo("BX-001");
        reimbursement.setInvoiceNo("INV-001");
        reimbursement.setApplicantName("alice");
        reimbursement.setAmount(new BigDecimal("500.00"));
        reimbursement.setStatus("PENDING");
        Page<Reimbursement> reimbursementPage = new Page<>(1, 5000);
        reimbursementPage.setRecords(List.of(reimbursement));
        when(reimbursementService.pageList(anyInt(), anyInt(), any(), any())).thenReturn(reimbursementPage);

        RiskRecordVO risk = new RiskRecordVO();
        risk.setId(9L);
        risk.setInvoiceId(1L);
        risk.setInvoiceNo("INV-001");
        risk.setContractId(2L);
        risk.setContractName("采购合同");
        risk.setIsMatch(0);
        risk.setRiskLevel("HIGH");
        risk.setRiskDescription("超过单次付款上限");
        risk.setInvoiceAmount(new BigDecimal("60000.00"));
        risk.setContractAmount(new BigDecimal("50000.00"));
        Page<RiskRecordVO> riskPage = new Page<>(1, 5000);
        riskPage.setRecords(List.of(risk));
        when(riskRecordService.pageRecords(anyInt(), anyInt(), any())).thenReturn(riskPage);

        String contractCsv = export("contracts", "1");
        assertTrue(contractCsv.contains("合同编号,合同名称,供应商"));
        assertTrue(contractCsv.contains("CT-001,采购合同,供应商A,100000.00,50000.00"));
        assertTrue(contractCsv.contains("生效"));

        String reimbursementCsv = export("reimbursements", null);
        assertTrue(reimbursementCsv.contains("报销单号,关联发票号,申请人"));
        assertTrue(reimbursementCsv.contains("BX-001,INV-001,alice"));

        String riskCsv = export("risk", "HIGH");
        assertTrue(riskCsv.contains("风险等级"));
        assertTrue(riskCsv.contains("不匹配,HIGH,超过单次付款上限,60000.00,50000.00"));
    }

    @Test
    @DisplayName("不支持的报表类型返回 400")
    void unsupportedTypeRejected() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> reportService.exportCsv("unknown", null));
        assertEquals(400, ex.getCode());
    }
}
