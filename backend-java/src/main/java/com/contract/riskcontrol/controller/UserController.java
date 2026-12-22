package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.dto.UserVO;
import com.contract.riskcontrol.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Tag(name = "用户管理", description = "管理员维护用户与分配角色（仅 ADMIN）")
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "分页查询用户", description = "支持按用户名/姓名/邮箱关键字、角色与状态筛选")
    @GetMapping
    public Result<Page<UserVO>> pageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "角色: ADMIN/FINANCE/LEGAL/USER") @RequestParam(required = false) String role,
            @Parameter(description = "状态: 1-启用, 0-禁用") @RequestParam(required = false) Integer status) {
        return Result.success(userService.pageList(pageNum, pageSize, keyword, role, status));
    }

    @Operation(summary = "分配用户角色", description = "可选 ADMIN/FINANCE/LEGAL/USER；不能修改自己的角色")
    @PutMapping("/{id}/role")
    public Result<UserVO> updateRole(@PathVariable Long id,
                                     @RequestParam String role,
                                     Authentication authentication) {
        String operator = authentication != null ? authentication.getName() : null;
        return Result.success(userService.updateRole(id, role, operator));
    }

    @Operation(summary = "启用/禁用用户", description = "状态 1-启用, 0-禁用；不能禁用自己")
    @PutMapping("/{id}/status")
    public Result<UserVO> updateStatus(@PathVariable Long id,
                                       @RequestParam Integer status,
                                       Authentication authentication) {
        String operator = authentication != null ? authentication.getName() : null;
        return Result.success(userService.updateStatus(id, status, operator));
    }

    @Operation(summary = "重置用户密码", description = "管理员为指定用户设置新密码")
    @PutMapping("/{id}/reset-password")
    public Result<Void> resetPassword(@PathVariable Long id,
                                      @RequestParam(defaultValue = "123456") String newPassword) {
        userService.resetPassword(id, newPassword);
        return Result.success();
    }
}
