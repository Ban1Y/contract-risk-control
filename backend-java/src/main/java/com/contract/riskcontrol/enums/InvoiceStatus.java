package com.contract.riskcontrol.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

@Getter
public enum InvoiceStatus {
    
    PENDING("PENDING", "待审核"),
    APPROVED("APPROVED", "已通过"),
    REJECTED("REJECTED", "已拒绝");

    @EnumValue
    private final String code;
    private final String desc;

    InvoiceStatus(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
