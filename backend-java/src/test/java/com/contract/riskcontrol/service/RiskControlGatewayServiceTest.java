package com.contract.riskcontrol.service;

import com.contract.riskcontrol.dto.RiskAnalysisRequest;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;
import com.contract.riskcontrol.service.impl.RiskControlGatewayServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.net.ConnectException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("风控网关调用与降级")
class RiskControlGatewayServiceTest {

    private RiskControlGatewayServiceImpl buildService(WebClient webClient) {
        return new RiskControlGatewayServiceImpl(webClient, null, null, null, null, null);
    }

    private RiskAnalysisRequest buildRequest() {
        RiskAnalysisRequest request = new RiskAnalysisRequest();
        request.setInvoiceId(1L);
        request.setContractId(1L);
        request.setInvoiceAmount(new BigDecimal("50850.00"));
        request.setContractLimit(new BigDecimal("50000.00"));
        request.setContractMd5("md5-test");
        return request;
    }

    @Test
    @DisplayName("Python 服务不可用时降级为 UNKNOWN，而不是误报高风险")
    void fallbackWhenPythonUnavailable() {
        WebClient webClient = WebClient.builder()
                .baseUrl("http://python-not-running")
                .exchangeFunction(request -> Mono.error(new ConnectException("Connection refused")))
                .build();

        RiskAnalysisResponse response = buildService(webClient).sendToPythonService(buildRequest());

        assertEquals("UNKNOWN", response.getRiskLevel());
        assertEquals("SERVICE_UNAVAILABLE", response.getAnalysisMode());
        assertTrue(response.getDegraded());
        assertFalse(response.getIsMatch());
    }

    @Test
    @DisplayName("连续失败达到阈值后触发熔断，后续请求不再发起调用")
    void circuitBreakerOpensAfterConsecutiveFailures() {
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger(0);
        WebClient webClient = WebClient.builder()
                .baseUrl("http://python-not-running")
                .exchangeFunction(request -> {
                    calls.incrementAndGet();
                    return Mono.error(new ConnectException("Connection refused"));
                })
                .build();

        RiskControlGatewayServiceImpl service = buildService(webClient);
        for (int i = 0; i < 3; i++) {
            service.sendToPythonService(buildRequest());
        }
        RiskAnalysisResponse circuitOpenResponse = service.sendToPythonService(buildRequest());

        assertEquals(3, calls.get(), "熔断后不应继续发起 HTTP 调用");
        assertTrue(circuitOpenResponse.getDegraded());
        assertEquals("UNKNOWN", circuitOpenResponse.getRiskLevel());
        assertTrue(circuitOpenResponse.getRiskDescription().contains("熔断"));
    }

    @Test
    @DisplayName("Python 正常返回时映射为大模型结论")
    void mapSuccessfulResponse() {
        String body = """
                {
                  "code": 200,
                  "message": "success",
                  "data": {
                    "is_match": true,
                    "invoice_amount": "45000.00",
                    "contract_limit": "50000.00",
                    "risk_level": "低风险",
                    "risk_description": "发票金额在合同限额内",
                    "contract_reference": "第2页第1条",
                    "analysis_mode": "LLM",
                    "risks": [
                      {
                        "type": "金额比对通过",
                        "severity": "低风险",
                        "page": 2,
                        "evidence": "第2页第1条",
                        "suggestion": "可继续审批"
                      }
                    ]
                  }
                }
                """;

        WebClient webClient = WebClient.builder()
                .baseUrl("http://python-test")
                .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body(body)
                        .build()))
                .build();

        RiskAnalysisResponse response = buildService(webClient).sendToPythonService(buildRequest());

        assertTrue(response.getIsMatch());
        assertEquals("低风险", response.getRiskLevel());
        assertEquals("LLM", response.getAnalysisMode());
        assertFalse(response.getDegraded());
        assertEquals(new BigDecimal("50000.00"), response.getContractLimit());
        assertEquals(1, response.getRisks().size());
        assertEquals("金额比对通过", response.getRisks().get(0).getType());
        assertEquals(2, response.getRisks().get(0).getPage());
    }
}
