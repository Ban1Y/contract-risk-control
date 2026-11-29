package com.contract.riskcontrol.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

@Getter
public enum ReimbursementStatus {
    
    DRAFT("DRAFT", "草稿"),
    PENDING("PENDING", "待审批"),
    APPROVED("APPROVED", "已通过"),
    REJECTED("REJECTED", "已拒绝");

    @EnumValue
    private final String code;
    private final String desc;

    ReimbursementStatus(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
