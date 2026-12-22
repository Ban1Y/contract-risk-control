package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.entity.Notification;

import java.util.Collection;

public interface NotificationService extends IService<Notification> {

    /**
     * 向指定用户投递一条站内通知。
     */
    void send(String username, String title, String content, String type, String bizType, Long bizId);

    /**
     * 向指定角色下的所有启用用户投递通知。
     */
    void sendToRoles(Collection<String> roles, String title, String content, String type,
                     String bizType, Long bizId);

    Page<Notification> pageList(String username, int pageNum, int pageSize, Boolean unreadOnly);

    long unreadCount(String username);

    boolean markRead(String username, Long id);

    void markAllRead(String username);
}
