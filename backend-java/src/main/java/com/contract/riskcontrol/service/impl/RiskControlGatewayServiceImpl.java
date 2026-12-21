package com.contract.riskcontrol.service.impl;

import com.contract.riskcontrol.dto.RiskAnalysisRequest;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;
import com.contract.riskcontrol.entity.Contract;
import com.contract.riskcontrol.entity.Invoice;
import com.contract.riskcontrol.entity.Supplier;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.service.ContractService;
import com.contract.riskcontrol.service.FileStorageService;
import com.contract.riskcontrol.service.InvoiceService;
import com.contract.riskcontrol.service.RiskControlGatewayService;
import com.contract.riskcontrol.service.RiskRecordService;
import com.contract.riskcontrol.service.SupplierService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;

/**
 * 风控分析网关：Java 侧唯一编排点（Controller → 本类 → Python → 落库）
 *
 * 调用顺序：
 * 1) 查发票 / 合同，不存在抛 404；
 * 2) 业务一致性校验：发票必须关联所选合同、两边供应商必须一致，否则 400；
 * 3) 组装 RiskAnalysisRequest：金额 / 限额 / 信用分全部取自数据库字段；
 * 4) 合同对象名换成 10 分钟预签名 URL（失败置 null，交给 Python 降级）；
 * 5) WebClient 调 Python，显式透传 traceId；
 * 6) 解析 {code,message,data} 统一响应；
 * 7) 落 t_risk_record（失败只记日志，不影响返回给前端）。
 *
 * 注意：本类没有 @Transactional，MinIO 与 MySQL 之间不具备原子性；
 * 熔断状态是进程内变量，多实例部署时各算各的。
 */
@Slf4j
@Service
public class RiskControlGatewayServiceImpl implements RiskControlGatewayService {

    private static final String CONTRACT_BUCKET = "contracts";
    private static final String MODE_LLM = "LLM";
    private static final String MODE_SERVICE_UNAVAILABLE = "SERVICE_UNAVAILABLE";

    /** 连续失败阈值与熔断持续时间 */
    private static final int FAILURE_THRESHOLD = 3;
    private static final long CIRCUIT_OPEN_MILLIS = 30_000L;

    private final WebClient pythonWebClient;
    private final InvoiceService invoiceService;
    private final ContractService contractService;
    private final FileStorageService fileStorageService;
    private final RiskRecordService riskRecordService;
    private final SupplierService supplierService;

    // 熔断状态：AtomicInteger 保证失败计数线程安全；circuitOpenUntil 表示"打开到哪个时间点"，
    // 用 volatile 保证多线程可见。两者都只在单个 JVM 内有效。
    private final java.util.concurrent.atomic.AtomicInteger consecutiveFailures =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private volatile long circuitOpenUntil = 0L;

    public RiskControlGatewayServiceImpl(
            @Qualifier("pythonWebClient") WebClient pythonWebClient,
            InvoiceService invoiceService,
            ContractService contractService,
            FileStorageService fileStorageService,
            RiskRecordService riskRecordService,
            SupplierService supplierService) {
        this.pythonWebClient = pythonWebClient;
        this.invoiceService = invoiceService;
        this.contractService = contractService;
        this.fileStorageService = fileStorageService;
        this.riskRecordService = riskRecordService;
        this.supplierService = supplierService;
    }

    @Override
    public RiskAnalysisResponse analyzeRisk(Long invoiceId, Long contractId) {
        // 存在性校验：直接抛业务异常，由全局异常处理器转成 404
        Invoice invoice = invoiceService.getById(invoiceId);
        if (invoice == null) {
            throw new BusinessException(404, "发票不存在: " + invoiceId);
        }

        Contract contract = contractService.getById(contractId);
        if (contract == null) {
            throw new BusinessException(404, "合同不存在: " + contractId);
        }

        // 业务一致性校验：避免拿错合同或跨供应商比对，得出无效结论
        if (invoice.getContractId() != null && !invoice.getContractId().equals(contractId)) {
            throw new BusinessException(400, "发票未关联到所选合同，请选择该发票对应的合同后再分析");
        }
        if (invoice.getSupplierId() != null && contract.getSupplierId() != null
                && !invoice.getSupplierId().equals(contract.getSupplierId())) {
            throw new BusinessException(400, "发票供应商与合同供应商不一致，无法进行交叉风控比对");
        }

        RiskAnalysisRequest request = new RiskAnalysisRequest();
        request.setInvoiceId(invoiceId);
        request.setInvoiceNo(invoice.getInvoiceNo());
        request.setInvoiceAmount(invoice.getTotalAmount());
        request.setTaxAmount(invoice.getTaxAmount());
        request.setSupplierId(invoice.getSupplierId());
        request.setContractId(contractId);
        request.setContractName(contract.getContractName());
        request.setContractLimit(contract.getSinglePaymentLimit());
        request.setContractAmount(contract.getContractAmount());
        request.setContractUrl(resolveContractUrl(contract));
        request.setContractMd5(contract.getFileMd5());

        if (supplierService != null && invoice.getSupplierId() != null) {
            Supplier supplier = supplierService.getById(invoice.getSupplierId());
            if (supplier != null) {
                request.setSupplierName(supplier.getSupplierName());
                request.setSupplierCreditScore(supplier.getCreditScore());
            }
        }

        // 金额、限额、信用分全部来自数据库字段；Python 只做比对，不负责抽取金额
        RiskAnalysisResponse response = sendToPythonService(request);

        // 落库失败只告警不抛出：结论已经拿到，不能因为记录写入失败让用户拿不到结果
        // 代价是该次审查不会出现在"审查历史"里，属于已知取舍
        try {
            riskRecordService.saveRecord(request, response);
        } catch (Exception e) {
            log.error("风控记录保存失败: invoiceId={}, contractId={}", invoiceId, contractId, e);
        }

        return response;
    }

    /**
     * 把数据库中存储的对象名转换为可下载的预签名 URL；若已是完整 URL 则直接复用。
     * 转换失败时返回 null，由 Python 侧走数值比对降级，而不是抛出 500。
     */
    private String resolveContractUrl(Contract contract) {
        String fileUrl = contract.getFileUrl();
        // 没有文件时不抛错，返回 null，让 Python 走 NO_CONTRACT_URL 数值降级
        if (!StringUtils.hasText(fileUrl)) {
            log.info("合同未上传文件，将跳过原文语义核验: contractId={}", contract.getId());
            return null;
        }

        if (fileUrl.startsWith("http://") || fileUrl.startsWith("https://")) {
            return fileUrl;
        }

        try {
            // 内部服务间下载使用 10 分钟短签名，避免长期可访问的合同文件地址扩散
            String presignedUrl = fileStorageService.getFileUrl(CONTRACT_BUCKET, extractObjectName(fileUrl), 600);
            log.info("已为风控分析生成合同预签名URL: contractId={}", contract.getId());
            return presignedUrl;
        } catch (Exception e) {
            log.warn("合同预签名URL生成失败，将跳过原文语义核验: contractId={}, error={}",
                    contract.getId(), e.getMessage());
            return null;
        }
    }

    private String extractObjectName(String fileUrl) {
        String path = fileUrl;
        int queryIndex = path.indexOf('?');
        if (queryIndex >= 0) {
            path = path.substring(0, queryIndex);
        }
        int contractsIndex = path.indexOf("/" + CONTRACT_BUCKET + "/");
        if (contractsIndex >= 0) {
            return path.substring(contractsIndex + CONTRACT_BUCKET.length() + 2);
        }
        if (path.startsWith(CONTRACT_BUCKET + "/")) {
            return path.substring(CONTRACT_BUCKET.length() + 1);
        }
        int slashIndex = path.lastIndexOf('/');
        return slashIndex >= 0 ? path.substring(slashIndex + 1) : path;
    }

    @Override
    public RiskAnalysisResponse sendToPythonService(RiskAnalysisRequest request) {
        // 熔断打开期间不发起任何真实调用，直接返回降级结论（毫秒级返回，避免请求线程堆积等超时）
        if (isCircuitOpen()) {
            log.warn("AI 服务处于熔断保护期，直接返回降级结论: invoiceId={}", request.getInvoiceId());
            return buildFallbackResponse(request, "AI 服务连续异常，已触发熔断保护，请稍后重试");
        }

        log.info("发送风控分析请求到Python服务: invoiceId={}, contractId={}, contractLimit={}, hasContractFile={}",
                request.getInvoiceId(), request.getContractId(), request.getContractLimit(),
                request.getContractUrl() != null);

        try {
            // 在当前 HTTP 线程捕获 traceId 后显式透传，避免 Reactor 线程丢失 MDC
            String traceId = org.slf4j.MDC.get(com.contract.riskcontrol.config.TraceIdFilter.TRACE_ID_MDC_KEY);
            WebClient.RequestBodySpec requestSpec = pythonWebClient.post()
                    .uri("/api/v1/review");
            if (StringUtils.hasText(traceId)) {
                requestSpec = requestSpec.header(
                        com.contract.riskcontrol.config.TraceIdFilter.TRACE_ID_HEADER, traceId);
            }

            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> rawResponse = requestSpec
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(java.util.Map.class)
                    // 60s 与 Python 侧 LLM_REQUEST_TIMEOUT 对齐：宁可这里先超时转降级，也不无限等待
                    .timeout(Duration.ofSeconds(60))
                    // 业务是同步 MVC，必须 block 拿结果；WebClient 在这里只当"带超时的 HTTP 客户端"
                    .block();

            RiskAnalysisResponse response = extractFromApiResponse(rawResponse);
            markSuccess();

            log.info("风控分析完成: isMatch={}, riskLevel={}, mode={}",
                    response != null ? response.getIsMatch() : null,
                    response != null ? response.getRiskLevel() : null,
                    response != null ? response.getAnalysisMode() : null);

            return response;
        } catch (WebClientResponseException e) {
            // 4xx / 5xx 都算失败：401、403 说明密钥配置有问题，其余按服务不可用处理
            markFailure();
            log.error("调用Python服务HTTP异常: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString(), e);
            if (e.getStatusCode().value() == 401 || e.getStatusCode().value() == 403) {
                return buildFallbackResponse(request, "AI服务认证失败，请联系管理员检查API Key配置");
            }
            return buildFallbackResponse(request, "AI分析服务暂时不可用，请稍后重试");
        } catch (IllegalStateException e) {
            markFailure();
            if (e.getMessage() != null && e.getMessage().contains("timeout")) {
                log.error("调用Python服务超时: invoiceId={}", request.getInvoiceId(), e);
                return buildFallbackResponse(request, "AI分析服务响应超时，请稍后重试");
            }
            log.error("调用Python服务失败: {}", e.getMessage(), e);
            return buildFallbackResponse(request, "AI分析服务暂时不可用，请稍后重试");
        } catch (Exception e) {
            markFailure();
            log.error("调用Python服务失败: {}", e.getMessage(), e);
            return buildFallbackResponse(request, "AI分析服务暂时不可用，请稍后重试");
        }
    }

    /** 连续失败达到阈值后短路 30 秒，避免雪崩式无效调用（轻量熔断）。 */
    private boolean isCircuitOpen() {
        return System.currentTimeMillis() < circuitOpenUntil;
    }

    private void markSuccess() {
        consecutiveFailures.set(0);
        circuitOpenUntil = 0L;
    }

    private void markFailure() {
        // 达到阈值后打开熔断并把计数清零：30 秒后放行一次试探，成功即彻底恢复
        int failures = consecutiveFailures.incrementAndGet();
        if (failures >= FAILURE_THRESHOLD) {
            circuitOpenUntil = System.currentTimeMillis() + CIRCUIT_OPEN_MILLIS;
            consecutiveFailures.set(0);
            log.warn("AI 服务连续失败 {} 次，开启 {}ms 熔断保护", failures, CIRCUIT_OPEN_MILLIS);
        }
    }

    /**
     * 解析 Python 返回的 risks 数组；缺失或结构异常时返回空列表，由前端兜底展示。
     */
    private java.util.List<com.contract.riskcontrol.dto.RiskItem> parseRisks(Object rawRisks) {
        java.util.List<com.contract.riskcontrol.dto.RiskItem> risks = new java.util.ArrayList<>();
        if (!(rawRisks instanceof java.util.List<?> list)) {
            return risks;
        }

        for (Object entry : list) {
            if (!(entry instanceof java.util.Map<?, ?> map)) {
                continue;
            }
            com.contract.riskcontrol.dto.RiskItem item = new com.contract.riskcontrol.dto.RiskItem();
            item.setType(map.get("type") != null ? map.get("type").toString() : "未分类风险");
            item.setSeverity(map.get("severity") != null ? map.get("severity").toString() : null);
            item.setEvidence(map.get("evidence") != null ? map.get("evidence").toString() : null);
            item.setSuggestion(map.get("suggestion") != null ? map.get("suggestion").toString() : null);

            Object page = map.get("page");
            if (page instanceof Number number) {
                item.setPage(number.intValue());
            } else if (page != null) {
                try {
                    item.setPage(Integer.parseInt(page.toString()));
                } catch (NumberFormatException ignored) {
                    item.setPage(null);
                }
            }
            risks.add(item);
        }
        return risks;
    }

    private RiskAnalysisResponse buildFallbackResponse(RiskAnalysisRequest request, String message) {
        // 兜底响应固定 riskLevel=UNKNOWN：宁可显示"无等级"，也不给一个可能被误用的低风险
        RiskAnalysisResponse fallbackResponse = new RiskAnalysisResponse();
        fallbackResponse.setIsMatch(false);
        fallbackResponse.setRiskLevel("UNKNOWN");
        fallbackResponse.setRiskDescription(message + "。本次未完成条款核验，系统未给出风险等级，请勿直接据此审批。");
        fallbackResponse.setInvoiceAmount(request.getInvoiceAmount());
        fallbackResponse.setContractLimit(request.getContractLimit());
        fallbackResponse.setAnalysisMode(MODE_SERVICE_UNAVAILABLE);
        fallbackResponse.setDegraded(true);
        fallbackResponse.setSupplierCreditScore(request.getSupplierCreditScore());
        return fallbackResponse;
    }

    @SuppressWarnings("unchecked")
    private RiskAnalysisResponse extractFromApiResponse(java.util.Map<String, Object> rawResponse) {
        if (rawResponse == null) {
            throw new BusinessException("Python服务返回空响应");
        }

        // 注意：这里抛出的 BusinessException 会被 sendToPythonService 的 catch(Exception) 捕获，
        // 最终变成"服务不可用"降级结论，而不是 500 返回给前端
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

        Object analysisMode = data.get("analysis_mode");
        String mode = analysisMode != null ? analysisMode.toString() : MODE_LLM;
        response.setAnalysisMode(mode);
        // 只有 LLM 模式不算降级；其余三种都标记 degraded=true，前端会显著提示"未完成核验"
        response.setDegraded(!MODE_LLM.equalsIgnoreCase(mode));

        response.setRiskLevel((String) data.get("risk_level"));
        response.setRiskDescription((String) data.get("risk_description"));
        response.setContractReference((String) data.get("contract_reference"));
        response.setRisks(parseRisks(data.get("risks")));

        Object creditScore = data.get("supplier_credit_score");
        if (creditScore != null) {
            try {
                response.setSupplierCreditScore(new java.math.BigDecimal(creditScore.toString()));
            } catch (NumberFormatException e) {
                log.warn("供应商信用分格式异常: {}", creditScore);
            }
        }

        return response;
    }
}
