package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.entity.Notification;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.mapper.NotificationMapper;
import com.contract.riskcontrol.service.NotificationService;
import com.contract.riskcontrol.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.List;

@Service
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification>
        implements NotificationService {

    private final UserService userService;

    public NotificationServiceImpl(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void send(String username, String title, String content, String type,
                     String bizType, Long bizId) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(title)) {
            return;
        }
        Notification notification = new Notification();
        notification.setUsername(username.trim());
        notification.setTitle(title.trim());
        notification.setContent(content);
        notification.setType(StringUtils.hasText(type) ? type : "INFO");
        notification.setBizType(bizType);
        notification.setBizId(bizId);
        notification.setIsRead(0);
        this.save(notification);
    }

    @Override
    public void sendToRoles(Collection<String> roles, String title, String content, String type,
                            String bizType, Long bizId) {
        if (roles == null || roles.isEmpty()) {
            return;
        }
        List<String> usernames = userService.listUsernamesByRoles(roles);
        for (String username : usernames) {
            send(username, title, content, type, bizType, bizId);
        }
    }

    @Override
    public Page<Notification> pageList(String username, int pageNum, int pageSize, Boolean unreadOnly) {
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Notification::getUsername, username);
        if (Boolean.TRUE.equals(unreadOnly)) {
            wrapper.eq(Notification::getIsRead, 0);
        }
        wrapper.orderByDesc(Notification::getCreatedAt).orderByDesc(Notification::getId);
        return this.page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public long unreadCount(String username) {
        return this.count(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUsername, username)
                .eq(Notification::getIsRead, 0));
    }

    @Override
    public boolean markRead(String username, Long id) {
        Notification notification = this.getById(id);
        if (notification == null) {
            return false;
        }
        if (!notification.getUsername().equals(username)) {
            throw new BusinessException(403, "无权操作他人的通知");
        }
        if (Integer.valueOf(1).equals(notification.getIsRead())) {
            return true;
        }
        notification.setIsRead(1);
        return this.updateById(notification);
    }

    @Override
    public void markAllRead(String username) {
        this.update(new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getUsername, username)
                .eq(Notification::getIsRead, 0)
                .set(Notification::getIsRead, 1));
    }
}
