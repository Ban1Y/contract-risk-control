package com.contract.riskcontrol.service;

import com.contract.riskcontrol.dto.InvoiceOcrResult;
import org.springframework.web.multipart.MultipartFile;

public interface InvoiceOcrService {

    /**
     * 上传发票 PDF/图片到 Python AI 服务进行 OCR 字段抽取。
     */
    InvoiceOcrResult recognize(MultipartFile file);
}
