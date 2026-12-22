package com.contract.riskcontrol.service.impl;

import com.contract.riskcontrol.dto.InvoiceOcrResult;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.service.InvoiceOcrService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class InvoiceOcrServiceImpl implements InvoiceOcrService {

    private final WebClient pythonWebClient;

    public InvoiceOcrServiceImpl(@Qualifier("pythonWebClient") WebClient pythonWebClient) {
        this.pythonWebClient = pythonWebClient;
    }

    @Override
    public InvoiceOcrResult recognize(MultipartFile file) {
        try {
            byte[] bytes = file.getBytes();
            String filename = StringUtils.hasText(file.getOriginalFilename())
                    ? file.getOriginalFilename() : "invoice.pdf";
            String contentType = StringUtils.hasText(file.getContentType())
                    ? file.getContentType() : guessContentType(filename);

            MultipartBodyBuilder builder = new MultipartBodyBuilder();
            ByteArrayResource resource = new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    return filename;
                }
            };
            builder.part("file", resource).contentType(MediaType.parseMediaType(contentType));

            @SuppressWarnings("unchecked")
            Map<String, Object> raw = pythonWebClient.post()
                    .uri("/api/v1/ocr/invoice")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(BodyInserters.fromMultipartData(builder.build()))
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(60))
                    .block();

            return parseResponse(raw);
        } catch (BusinessException e) {
            throw e;
        } catch (WebClientResponseException e) {
            log.error("OCR 服务返回异常状态: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException(503, "发票 OCR 服务暂不可用，请稍后重试");
        } catch (Exception e) {
            log.error("调用发票 OCR 服务失败: {}", e.getMessage(), e);
            throw new BusinessException(503, "发票 OCR 服务暂不可用，请确认 AI 服务已启动后重试");
        }
    }

    private InvoiceOcrResult parseResponse(Map<String, Object> raw) {
        if (raw == null) {
            throw new BusinessException(503, "发票 OCR 服务未返回结果");
        }
        Object codeObj = raw.get("code");
        int code = codeObj instanceof Number number ? number.intValue() : 500;
        if (code != 200) {
            String message = raw.get("message") == null ? "发票识别失败" : String.valueOf(raw.get("message"));
            throw new BusinessException(code, message);
        }

        Object dataObj = raw.get("data");
        if (!(dataObj instanceof Map<?, ?> data)) {
            throw new BusinessException(503, "发票 OCR 服务返回数据格式异常");
        }

        InvoiceOcrResult result = new InvoiceOcrResult();
        result.setInvoiceNo(str(data.get("invoice_no")));
        result.setInvoiceDate(str(data.get("invoice_date")));
        result.setSupplierName(str(data.get("supplier_name")));
        result.setSupplierTaxNo(str(data.get("supplier_tax_no")));
        result.setAmount(decimal(data.get("amount")));
        result.setTaxAmount(decimal(data.get("tax_amount")));
        result.setTotalAmount(decimal(data.get("total_amount")));
        result.setInvoiceType(str(data.get("invoice_type")));
        Object confidence = data.get("confidence");
        result.setConfidence(confidence instanceof Number number ? number.intValue() : null);
        result.setTextPreview(str(data.get("text_preview")));
        result.setEngine(str(data.get("engine")));

        List<String> warnings = new ArrayList<>();
        Object warningsObj = data.get("warnings");
        if (warningsObj instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    warnings.add(String.valueOf(item));
                }
            }
        }
        result.setWarnings(warnings);
        return result;
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private BigDecimal decimal(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text)) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String guessContentType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG_VALUE;
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return MediaType.IMAGE_JPEG_VALUE;
        }
        return MediaType.APPLICATION_PDF_VALUE;
    }
}
