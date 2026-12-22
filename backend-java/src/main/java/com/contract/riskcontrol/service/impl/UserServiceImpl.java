package com.contract.riskcontrol.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.contract.riskcontrol.dto.RegisterRequest;
import com.contract.riskcontrol.dto.UserVO;
import com.contract.riskcontrol.entity.User;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.mapper.UserMapper;
import com.contract.riskcontrol.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private static final Set<String> ALLOWED_ROLES = Set.of("ADMIN", "FINANCE", "LEGAL", "USER");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,30}$");
    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final int MAX_PASSWORD_LENGTH = 64;

    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public User getByUsername(String username) {
        return getOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .eq(User::getStatus, 1));
    }

    @Override
    public UserVO register(RegisterRequest request) {
        if (request == null) {
            throw new BusinessException(400, "注册信息不能为空");
        }
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new BusinessException(400, "用户名需为 3~30 位字母、数字或下划线");
        }
        validatePassword(request.getPassword(), "密码");
        if (request.getPassword().equals(username)) {
            throw new BusinessException(400, "密码不能与用户名相同");
        }
        if (this.count(new LambdaQueryWrapper<User>().eq(User::getUsername, username)) > 0) {
            throw new BusinessException(400, "用户名已存在: " + username);
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(StringUtils.hasText(request.getRealName()) ? request.getRealName().trim() : username);
        user.setEmail(StringUtils.hasText(request.getEmail()) ? request.getEmail().trim() : null);
        user.setPhone(StringUtils.hasText(request.getPhone()) ? request.getPhone().trim() : null);
        // 自助注册只能获得普通员工角色，角色提升必须由管理员在用户管理中操作
        user.setRole("USER");
        user.setStatus(1);
        try {
            this.save(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(400, "用户名已存在: " + username);
        }
        return toVO(user);
    }

    @Override
    public void changePassword(String username, String oldPassword, String newPassword) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException(401, "未登录或登录已过期");
        }
        validatePassword(newPassword, "新密码");
        User user = this.getOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (!StringUtils.hasText(oldPassword) || !passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException(400, "原密码不正确");
        }
        if (oldPassword.equals(newPassword)) {
            throw new BusinessException(400, "新密码不能与原密码相同");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        this.updateById(user);
    }

    @Override
    public UserVO toVO(User user) {
        if (user == null) {
            return null;
        }
        UserVO vo = new UserVO();
        BeanUtils.copyProperties(user, vo);
        return vo;
    }

    @Override
    public Page<UserVO> pageList(int pageNum, int pageSize, String keyword, String role, Integer status) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, kw)
                    .or().like(User::getRealName, kw)
                    .or().like(User::getEmail, kw));
        }
        if (StringUtils.hasText(role)) {
            wrapper.eq(User::getRole, role.trim().toUpperCase(Locale.ROOT));
        }
        if (status != null) {
            wrapper.eq(User::getStatus, status);
        }
        wrapper.orderByDesc(User::getCreatedAt);

        Page<User> userPage = this.page(new Page<>(pageNum, pageSize), wrapper);
        Page<UserVO> voPage = new Page<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal());
        voPage.setRecords(userPage.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public UserVO updateRole(Long id, String role, String operator) {
        String normalized = role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_ROLES.contains(normalized)) {
            throw new BusinessException(400, "非法的角色: " + role + "，可选 ADMIN/FINANCE/LEGAL/USER");
        }
        User user = this.getById(id);
        if (user == null) {
            throw new BusinessException(404, "用户不存在: " + id);
        }
        if (user.getUsername().equals(operator)) {
            throw new BusinessException(400, "不能修改自己的角色，请由其他管理员操作");
        }
        if ("ADMIN".equals(user.getRole()) && !"ADMIN".equals(normalized)) {
            long adminCount = this.count(new LambdaQueryWrapper<User>()
                    .eq(User::getRole, "ADMIN").eq(User::getStatus, 1).ne(User::getId, id));
            if (adminCount == 0) {
                throw new BusinessException(400, "系统至少需要保留一个可用的管理员账号");
            }
        }
        user.setRole(normalized);
        this.updateById(user);
        return toVO(user);
    }

    @Override
    public UserVO updateStatus(Long id, Integer status, String operator) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(400, "用户状态只能为 1(启用) 或 0(禁用)");
        }
        User user = this.getById(id);
        if (user == null) {
            throw new BusinessException(404, "用户不存在: " + id);
        }
        if (user.getUsername().equals(operator)) {
            throw new BusinessException(400, "不能禁用当前登录的管理员账号");
        }
        if ("ADMIN".equals(user.getRole()) && status == 0) {
            long adminCount = this.count(new LambdaQueryWrapper<User>()
                    .eq(User::getRole, "ADMIN").eq(User::getStatus, 1).ne(User::getId, id));
            if (adminCount == 0) {
                throw new BusinessException(400, "系统至少需要保留一个可用的管理员账号");
            }
        }
        user.setStatus(status);
        this.updateById(user);
        return toVO(user);
    }

    @Override
    public void resetPassword(Long id, String newPassword) {
        validatePassword(newPassword, "新密码");
        User user = this.getById(id);
        if (user == null) {
            throw new BusinessException(404, "用户不存在: " + id);
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        this.updateById(user);
    }

    @Override
    public List<String> listUsernamesByRoles(Collection<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return List.of();
        }
        return this.list(new LambdaQueryWrapper<User>()
                        .eq(User::getStatus, 1)
                        .in(User::getRole, roles))
                .stream()
                .map(User::getUsername)
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
    }

    private void validatePassword(String password, String label) {
        if (!StringUtils.hasText(password)) {
            throw new BusinessException(400, label + "不能为空");
        }
        if (password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
            throw new BusinessException(400, label + "长度需为 " + MIN_PASSWORD_LENGTH + "~" + MAX_PASSWORD_LENGTH + " 个字符");
        }
    }
}
