package com.contract.riskcontrol.service;

import com.contract.riskcontrol.dto.RegisterRequest;
import com.contract.riskcontrol.dto.UserVO;
import com.contract.riskcontrol.entity.User;
import com.contract.riskcontrol.exception.BusinessException;
import com.contract.riskcontrol.mapper.UserMapper;
import com.contract.riskcontrol.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("用户服务测试：注册、改密、角色与状态管理")
class UserServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(passwordEncoder);
        ReflectionTestUtils.setField(userService, "baseMapper", userMapper);
    }

    private RegisterRequest registerRequest(String username, String password) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(username);
        request.setPassword(password);
        request.setRealName("测试用户");
        return request;
    }

    @Test
    @DisplayName("注册成功：默认 USER 角色且密码加密，返回对象不含密码")
    void registerSuccess() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("secret1")).thenReturn("encoded-secret");
        when(userMapper.insert(any(User.class))).thenReturn(1);

        UserVO vo = userService.register(registerRequest("alice_01", "secret1"));

        assertEquals("alice_01", vo.getUsername());
        assertEquals("USER", vo.getRole());
        assertEquals(1, vo.getStatus());
        verify(passwordEncoder).encode("secret1");
        verify(userMapper).insert(argThat(user -> "encoded-secret".equals(user.getPassword())
                && "USER".equals(user.getRole())));
    }

    @Test
    @DisplayName("注册校验：非法用户名与弱密码被拒绝")
    void registerValidation() {
        BusinessException invalidName = assertThrows(BusinessException.class,
                () -> userService.register(registerRequest("ab", "secret1")));
        assertEquals(400, invalidName.getCode());

        BusinessException weakPassword = assertThrows(BusinessException.class,
                () -> userService.register(registerRequest("alice_01", "123")));
        assertEquals(400, weakPassword.getCode());
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    @DisplayName("注册校验：用户名已存在时拒绝")
    void registerDuplicateUsername() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.register(registerRequest("alice_01", "secret1")));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("已存在"));
    }

    @Test
    @DisplayName("修改密码：校验原密码并更新加密后的新密码")
    void changePasswordSuccess() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice_01");
        user.setPassword("old-encoded");
        when(userMapper.selectOne(any(), anyBoolean())).thenReturn(user);
        when(passwordEncoder.matches("oldPass1", "old-encoded")).thenReturn(true);
        when(passwordEncoder.encode("newPass1")).thenReturn("new-encoded");
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        userService.changePassword("alice_01", "oldPass1", "newPass1");

        assertEquals("new-encoded", user.getPassword());
        verify(userMapper).updateById(user);
    }

    @Test
    @DisplayName("修改密码：原密码错误时拒绝")
    void changePasswordWrongOldPassword() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice_01");
        user.setPassword("old-encoded");
        when(userMapper.selectOne(any(), anyBoolean())).thenReturn(user);
        when(passwordEncoder.matches("wrong-pass", "old-encoded")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword("alice_01", "wrong-pass", "newPass1"));
        assertEquals(400, ex.getCode());
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    @DisplayName("角色分配：禁止修改自己的角色")
    void updateRoleCannotModifySelf() {
        User self = new User();
        self.setId(1L);
        self.setUsername("admin");
        self.setRole("ADMIN");
        when(userMapper.selectById(1L)).thenReturn(self);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateRole(1L, "FINANCE", "admin"));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("角色分配：不能把最后一个管理员降级")
    void updateRoleKeepsAtLeastOneAdmin() {
        User admin = new User();
        admin.setId(2L);
        admin.setUsername("admin2");
        admin.setRole("ADMIN");
        when(userMapper.selectById(2L)).thenReturn(admin);
        when(userMapper.selectCount(any())).thenReturn(0L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateRole(2L, "USER", "admin"));
        assertEquals(400, ex.getCode());
        verify(userMapper, never()).updateById(any(User.class));
    }

    @Test
    @DisplayName("角色分配：成功更新为合法角色")
    void updateRoleSuccess() {
        User user = new User();
        user.setId(3L);
        user.setUsername("bob");
        user.setRole("USER");
        when(userMapper.selectById(3L)).thenReturn(user);
        when(userMapper.updateById(any(User.class))).thenReturn(1);

        UserVO vo = userService.updateRole(3L, "finance", "admin");

        assertEquals("FINANCE", vo.getRole());
        verify(userMapper).updateById(user);
    }

    @Test
    @DisplayName("启停账号：禁止禁用自己")
    void updateStatusCannotDisableSelf() {
        User self = new User();
        self.setId(1L);
        self.setUsername("admin");
        self.setRole("ADMIN");
        when(userMapper.selectById(1L)).thenReturn(self);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateStatus(1L, 0, "admin"));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("按角色解析启用用户用户名")
    void listUsernamesByRoles() {
        User u1 = new User();
        u1.setUsername("finance1");
        User u2 = new User();
        u2.setUsername("finance2");
        when(userMapper.selectList(any())).thenReturn(List.of(u1, u2));

        List<String> names = userService.listUsernamesByRoles(List.of("FINANCE"));

        assertEquals(List.of("finance1", "finance2"), names);
    }
}
