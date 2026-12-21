package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.dto.RiskAnalysisRequest;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;
import com.contract.riskcontrol.dto.RiskRecordVO;
import com.contract.riskcontrol.entity.RiskRecord;
import com.contract.riskcontrol.mapper.RiskRecordMapper;
import com.contract.riskcontrol.service.RiskRecordService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Slf4j
@Service
public class RiskRecordServiceImpl extends ServiceImpl<RiskRecordMapper, RiskRecord>
        implements RiskRecordService {

    private final ObjectMapper objectMapper;

    public RiskRecordServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public RiskRecord saveRecord(RiskAnalysisRequest request, RiskAnalysisResponse response) {
        RiskRecord record = new RiskRecord();
        record.setInvoiceId(request.getInvoiceId());
        record.setContractId(request.getContractId());
        record.setIsMatch(Boolean.TRUE.equals(response.getIsMatch()) ? 1 : 0);
        record.setRiskLevel(normalizeRiskLevel(response.getRiskLevel()));
        record.setRiskDescription(response.getRiskDescription());
        record.setInvoiceAmount(response.getInvoiceAmount() != null
                ? response.getInvoiceAmount() : request.getInvoiceAmount());
        record.setContractAmount(response.getContractLimit() != null
                ? response.getContractLimit() : request.getContractLimit());
        record.setCreatedAt(LocalDateTime.now());

        try {
            record.setAnalysisResult(objectMapper.writeValueAsString(response));
        } catch (Exception e) {
            log.warn("风控结论序列化失败，仅保存关键字段: {}", e.getMessage());
        }

        this.save(record);
        log.info("风控记录已保存: recordId={}, riskLevel={}, degraded={}",
                record.getId(), record.getRiskLevel(), response.getDegraded());
        return record;
    }

    @Override
    public Page<RiskRecordVO> pageRecords(int pageNum, int pageSize, String riskLevel) {
        Page<RiskRecordVO> page = new Page<>(pageNum, pageSize);
        String level = StringUtils.hasText(riskLevel) ? riskLevel.trim().toUpperCase() : null;
        return baseMapper.selectRecordPage(page, level);
    }

    private String normalizeRiskLevel(String riskLevel) {
        if (!StringUtils.hasText(riskLevel)) {
            return "LOW";
        }
        String value = riskLevel.trim();
        if ("UNKNOWN".equalsIgnoreCase(value)) {
            return "UNKNOWN";
        }
        if (value.contains("高") || "HIGH".equalsIgnoreCase(value)) {
            return "HIGH";
        }
        if (value.contains("中") || "MEDIUM".equalsIgnoreCase(value)) {
            return "MEDIUM";
        }
        return "LOW";
    }
}
