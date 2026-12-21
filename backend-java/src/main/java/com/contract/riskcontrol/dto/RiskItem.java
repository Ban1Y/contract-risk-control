package com.contract.riskcontrol.dto;

import lombok.Data;

/**
 * 单条结构化风险项，由 Python AI 服务返回后透传给前端渲染。
 */
@Data
public class RiskItem {

    private String type;

    private String severity;

    private Integer page;

    private String evidence;

    private String suggestion;
}
