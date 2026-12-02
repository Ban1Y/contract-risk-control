package com.contract.riskcontrol.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ActivityDTO {
    private Long id;
    private String type;
    private String content;
    private LocalDateTime timestamp;
}