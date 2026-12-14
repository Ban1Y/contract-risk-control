package com.contract.riskcontrol.service.impl;

import com.contract.riskcontrol.dto.RiskAnalysisRequest;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.service.ContractService;
import com.contract.riskcontrol.service.InvoiceService;
import com.contract.riskcontrol.service.RiskControlGatewayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;

@Slf4j
@Service
public class RiskControlGatewayServiceImpl implements RiskControlGatewayService {

    private final WebClient pythonWebClient;
    private final InvoiceService invoiceService;
    private final ContractService contractService;

    public RiskControlGatewayServiceImpl(
            @Qualifier("pythonWebClient") WebClient pythonWebClient,
            InvoiceService invoiceService,
            ContractService contractService) {
        this.pythonWebClient = pythonWebClient;
        this.invoiceService = invoiceService;
        this.contractService = contractService;
    }

    @Override
    public RiskAnalysisResponse analyzeRisk(Long invoiceId, Long contractId) {
        Invoice invoice = invoiceService.getById(invoiceId);
        if (invoice == null) {
            throw new BusinessException(404, "发票不存在: " + invoiceId);
        }

        Contract contract = contractService.getById(contractId);
        if (contract == null) {
            throw new BusinessException(404, "合同不存在: " + contractId);
        }

        RiskAnalysisRequest request = new RiskAnalysisRequest();
        request.setInvoiceId(invoiceId);
        request.setInvoiceNo(invoice.getInvoiceNo());
        request.setInvoiceAmount(invoice.getTotalAmount());
        request.setTaxAmount(invoice.getTaxAmount());
        request.setSupplierId(invoice.getSupplierId());
        request.setContractId(contractId);
        request.setContractUrl(contract.getFileUrl());

        return sendToPythonService(request);
    }

    @Override
    public RiskAnalysisResponse sendToPythonService(RiskAnalysisRequest request) {
        log.info("发送风控分析请求到Python服务: invoiceId={}, contractId={}",
                request.getInvoiceId(), request.getContractId());

        try {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> rawResponse = pythonWebClient.post()
                    .uri("/api/v1/review")
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(java.util.Map.class)
                    .timeout(Duration.ofSeconds(60))
                    .block();

            RiskAnalysisResponse response = extractFromApiResponse(rawResponse);

            log.info("风控分析完成: isMatch={}, riskLevel={}",
                    response != null ? response.getIsMatch() : null,
                    response != null ? response.getRiskLevel() : null);

            return response;
        } catch (WebClientResponseException e) {
            log.error("调用Python服务HTTP异常: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString(), e);
            if (e.getStatusCode().value() == 401 || e.getStatusCode().value() == 403) {
                return buildFallbackResponse("AI服务认证失败，请联系管理员检查API Key配置");
            }
            return buildFallbackResponse("AI分析服务暂时不可用，请稍后重试");
        } catch (IllegalStateException e) {
            if (e.getMessage() != null && e.getMessage().contains("timeout")) {
                log.error("调用Python服务超时: invoiceId={}", request.getInvoiceId(), e);
                return buildFallbackResponse("AI分析服务响应超时，请稍后重试");
            }
            log.error("调用Python服务失败: {}", e.getMessage(), e);
            return buildFallbackResponse("AI分析服务暂时不可用，请稍后重试");
        } catch (Exception e) {
            log.error("调用Python服务失败: {}", e.getMessage(), e);
            return buildFallbackResponse("AI分析服务暂时不可用，请稍后重试");
        }
    }

    private RiskAnalysisResponse buildFallbackResponse(String message) {
        RiskAnalysisResponse fallbackResponse = new RiskAnalysisResponse();
        fallbackResponse.setIsMatch(false);
        fallbackResponse.setRiskLevel("HIGH");
        fallbackResponse.setRiskDescription(message);
        return fallbackResponse;
    }

    @SuppressWarnings("unchecked")
    private RiskAnalysisResponse extractFromApiResponse(java.util.Map<String, Object> rawResponse) {
        if (rawResponse == null) {
            throw new BusinessException("Python服务返回空响应");
        }

        Integer code = (Integer) rawResponse.get("code");
        if (code == null || code != 200) {
            String message = (String) rawResponse.getOrDefault("message", "未知错误");
            throw new BusinessException("Python服务返回错误: " + message);
        }

        java.util.Map<String, Object> data = (java.util.Map<String, Object>) rawResponse.get("data");
        if (data == null) {
            throw new BusinessException("Python服务返回数据为空");
        }

        RiskAnalysisResponse response = new RiskAnalysisResponse();

        Object isMatch = data.get("is_match");
        response.setIsMatch(isMatch != null && Boolean.TRUE.equals(isMatch));

        Object invoiceAmount = data.get("invoice_amount");
        if (invoiceAmount != null) {
            response.setInvoiceAmount(new java.math.BigDecimal(invoiceAmount.toString()));
        }

        Object contractLimit = data.get("contract_limit");
        if (contractLimit != null) {
            try {
                response.setContractLimit(new java.math.BigDecimal(contractLimit.toString()));
            } catch (NumberFormatException e) {
                log.warn("合同限额格式异常: {}", contractLimit);
            }
        }

        response.setRiskLevel((String) data.get("risk_level"));
        response.setRiskDescription((String) data.get("risk_description"));
        response.setContractReference((String) data.get("contract_reference"));

        return response;
    }
}
