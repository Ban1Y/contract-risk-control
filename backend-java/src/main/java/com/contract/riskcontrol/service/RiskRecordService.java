package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.dto.RiskAnalysisRequest;
import com.contract.riskcontrol.dto.RiskAnalysisResponse;
import com.contract.riskcontrol.dto.RiskRecordVO;
import com.contract.riskcontrol.entity.RiskRecord;

public interface RiskRecordService extends IService<RiskRecord> {

    RiskRecord saveRecord(RiskAnalysisRequest request, RiskAnalysisResponse response);

    Page<RiskRecordVO> pageRecords(int pageNum, int pageSize, String riskLevel);
}
