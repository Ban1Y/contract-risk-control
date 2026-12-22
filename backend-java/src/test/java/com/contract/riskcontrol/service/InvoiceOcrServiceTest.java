package com.contract.riskcontrol.service;

import com.contract.riskcontrol.dto.InvoiceOcrResult;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.service.impl.InvoiceOcrServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("发票 OCR 服务：Python 网关结果映射与异常降级")
class InvoiceOcrServiceTest {

    private InvoiceOcrServiceImpl buildService(String responseBody) {
        WebClient client = WebClient.builder()
                .baseUrl("http://python-ocr-test")
                .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body(responseBody)
                        .build()))
                .build();
        return new InvoiceOcrServiceImpl(client);
    }

    private MockMultipartFile pdfFile() {
        return new MockMultipartFile("file", "invoice.pdf", "application/pdf", "%PDF-1.4 test".getBytes());
    }

    @Test
    @DisplayName("成功解析 OCR 返回字段")
    void recognizeSuccess() {
        String body = """
                {
                  "code": 200,
                  "message": "success",
                  "data": {
                    "invoice_no": "12345678901234567890",
                    "invoice_date": "2026-12-01",
                    "supplier_name": "上海供应链有限公司",
                    "supplier_tax_no": "91310000987654321Y",
                    "amount": "1000.00",
                    "tax_amount": "130.00",
                    "total_amount": "1130.00",
                    "invoice_type": "SPECIAL",
                    "confidence": 100,
                    "warnings": ["税额由价税合计减不含税金额推算"],
                    "text_preview": "增值税专用发票",
                    "engine": "PDF_TEXT"
                  }
                }
                """;

        InvoiceOcrResult result = buildService(body).recognize(pdfFile());

        assertEquals("12345678901234567890", result.getInvoiceNo());
        assertEquals("2026-12-01", result.getInvoiceDate());
        assertEquals("上海供应链有限公司", result.getSupplierName());
        assertEquals("91310000987654321Y", result.getSupplierTaxNo());
        assertEquals(new BigDecimal("1000.00"), result.getAmount());
        assertEquals(new BigDecimal("130.00"), result.getTaxAmount());
        assertEquals(new BigDecimal("1130.00"), result.getTotalAmount());
        assertEquals("SPECIAL", result.getInvoiceType());
        assertEquals(100, result.getConfidence());
        assertEquals("PDF_TEXT", result.getEngine());
        assertEquals(1, result.getWarnings().size());
    }

    @Test
    @DisplayName("Python 业务错误码原样透传")
    void recognizeBusinessError() {
        String body = """
                {"code": 400, "message": "PDF 未提取到文本层", "data": null}
                """;

        BusinessException ex = assertThrows(BusinessException.class,
                () -> buildService(body).recognize(pdfFile()));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("文本层"));
    }

    @Test
    @DisplayName("Python 服务不可用时返回 503 业务异常")
    void recognizeServiceUnavailable() {
        WebClient client = WebClient.builder()
                .baseUrl("http://python-ocr-test")
                .exchangeFunction(request -> Mono.error(new RuntimeException("connection refused")))
                .build();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> new InvoiceOcrServiceImpl(client).recognize(pdfFile()));
        assertEquals(503, ex.getCode());
    }
}
