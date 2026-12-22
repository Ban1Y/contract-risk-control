package com.contract.riskcontrol.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.contract.riskcontrol.dto.RegisterRequest;
import com.contract.riskcontrol.dto.UserVO;
import com.contract.riskcontrol.entity.User;

import java.util.Collection;
import java.util.List;

public interface UserService extends IService<User> {

    User getByUsername(String username);

    /**
     * 自助注册：角色固定为 USER，密码 BCrypt 加密存储。
     */
    UserVO register(RegisterRequest request);

    /**
     * 修改当前用户密码：需校验旧密码，新密码不得与旧密码相同。
     */
    void changePassword(String username, String oldPassword, String newPassword);

    UserVO toVO(User user);

    Page<UserVO> pageList(int pageNum, int pageSize, String keyword, String role, Integer status);

    /**
     * 管理员分配角色：禁止修改自己的角色，且系统至少保留一个管理员。
     */
    UserVO updateRole(Long id, String role, String operator);

    /**
     * 管理员启用/禁用账号：禁止禁用自己。
     */
    UserVO updateStatus(Long id, Integer status, String operator);

    /**
     * 管理员重置指定用户密码。
     */
    void resetPassword(Long id, String newPassword);

    List<String> listUsernamesByRoles(Collection<String> roles);
}
