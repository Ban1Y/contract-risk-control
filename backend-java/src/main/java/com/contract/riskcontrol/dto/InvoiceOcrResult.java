package com.contract.riskcontrol.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class InvoiceOcrResult {

    private String invoiceNo;

    private String invoiceDate;

    private String supplierName;

    private String supplierTaxNo;

    private BigDecimal amount;

    private BigDecimal taxAmount;

    private BigDecimal totalAmount;

    private String invoiceType;

    private Integer confidence;

    private List<String> warnings = new ArrayList<>();

    private String textPreview;

    /** 识别引擎：PDF_TEXT / TESSERACT / PDF_TEXT+LLM 等 */
    private String engine;
}
