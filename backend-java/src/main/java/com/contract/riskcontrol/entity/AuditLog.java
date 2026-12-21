package com.contract.riskcontrol.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作审计日志：记录所有写操作（POST/PUT/DELETE/PATCH）的执行人、参数、结果与耗时。
 */
@Data
@TableName("t_audit_log")
public class AuditLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("trace_id")
    private String traceId;

    @TableField("username")
    private String username;

    @TableField("role")
    private String role;

    @TableField("http_method")
    private String httpMethod;

    @TableField("request_uri")
    private String requestUri;

    @TableField("action")
    private String action;

    @TableField("params")
    private String params;

    @TableField("success")
    private Integer success;

    @TableField("error_message")
    private String errorMessage;

    @TableField("elapsed_ms")
    private Long elapsedMs;

    @TableField("client_ip")
    private String clientIp;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
