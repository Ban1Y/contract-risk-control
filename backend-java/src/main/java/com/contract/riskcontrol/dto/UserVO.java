package com.contract.riskcontrol.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户信息视图对象：永远不包含密码字段，供登录、注册与用户管理接口返回。
 */
@Data
public class UserVO {

    private Long id;

    private String username;

    private String realName;

    private String email;

    private String phone;

    private String role;

    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
