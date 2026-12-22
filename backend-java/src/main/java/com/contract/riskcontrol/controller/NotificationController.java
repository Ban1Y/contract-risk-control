package com.contract.riskcontrol.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.entity.Notification;
import com.contract.riskcontrol.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Tag(name = "消息通知", description = "站内消息列表、未读数与已读操作")
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Operation(summary = "分页查询当前用户通知")
    @GetMapping
    public Result<Page<Notification>> pageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "只看未读") @RequestParam(required = false) Boolean unreadOnly,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return Result.error(401, "未登录或登录已过期");
        }
        return Result.success(notificationService.pageList(authentication.getName(), pageNum, pageSize, unreadOnly));
    }

    @Operation(summary = "查询未读通知数量")
    @GetMapping("/unread-count")
    public Result<Long> unreadCount(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return Result.error(401, "未登录或登录已过期");
        }
        return Result.success(notificationService.unreadCount(authentication.getName()));
    }

    @Operation(summary = "标记单条通知已读")
    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return Result.error(401, "未登录或登录已过期");
        }
        boolean success = notificationService.markRead(authentication.getName(), id);
        return success ? Result.success() : Result.error(404, "通知不存在");
    }

    @Operation(summary = "全部标记已读")
    @PutMapping("/read-all")
    public Result<Void> markAllRead(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return Result.error(401, "未登录或登录已过期");
        }
        notificationService.markAllRead(authentication.getName());
        return Result.success();
    }
}
