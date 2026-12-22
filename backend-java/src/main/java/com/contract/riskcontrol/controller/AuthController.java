package com.contract.riskcontrol.controller;

import com.contract.riskcontrol.dto.ChangePasswordRequest;
import com.contract.riskcontrol.dto.RegisterRequest;
import com.contract.riskcontrol.dto.Result;
import com.contract.riskcontrol.dto.UserVO;
import com.contract.riskcontrol.entity.User;
import com.contract.riskcontrol.service.UserService;
import com.contract.riskcontrol.util.JwtUtil;
import com.contract.riskcontrol.util.TokenBlacklist;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.Map;

@Tag(name = "认证管理", description = "登录认证相关接口")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;
    private final TokenBlacklist tokenBlacklist;

    public AuthController(UserService userService, JwtUtil jwtUtil, PasswordEncoder passwordEncoder,
                          TokenBlacklist tokenBlacklist) {
        this.userService = userService;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
        this.tokenBlacklist = tokenBlacklist;
    }

    @Operation(summary = "用户登录")
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody LoginRequest loginRequest) {
        User user = userService.getByUsername(loginRequest.getUsername());
        if (user == null) {
            return Result.error(401, "用户名或密码错误");
        }

        if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            return Result.error(401, "用户名或密码错误");
        }

        if (user.getStatus() != 1) {
            return Result.error(403, "账号已被禁用");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());

        Map<String, Object> data = Map.of(
                "token", token,
                "userInfo", Map.of(
                        "id", user.getId(),
                        "username", user.getUsername(),
                        "realName", user.getRealName() != null ? user.getRealName() : user.getUsername(),
                        "role", user.getRole() != null ? user.getRole() : "USER"
                )
        );

        return Result.success(data);
    }

    @Operation(summary = "用户注册", description = "自助注册普通员工账号，角色固定为 USER，需由管理员后续分配角色")
    @PostMapping("/register")
    public Result<UserVO> register(@RequestBody RegisterRequest request) {
        return Result.success(userService.register(request));
    }

    @Operation(summary = "修改当前用户密码", description = "校验原密码后更新密码，并使当前令牌失效需重新登录")
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody ChangePasswordRequest request,
                                       Authentication authentication,
                                       @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return Result.error(401, "未登录或登录已过期");
        }
        userService.changePassword(authentication.getName(), request.getOldPassword(), request.getNewPassword());
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            try {
                tokenBlacklist.revoke(token, jwtUtil.getExpirationFromToken(token));
            } catch (Exception ignored) {
                // 令牌解析失败时无需加入黑名单
            }
        }
        return Result.success();
    }

    @Operation(summary = "用户登出", description = "将当前令牌加入黑名单，过期前不可再次使用")
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            try {
                Date expiration = jwtUtil.getExpirationFromToken(token);
                tokenBlacklist.revoke(token, expiration);
            } catch (Exception ignored) {
                // 令牌本身已失效时无需加入黑名单
            }
        }
        return Result.success();
    }

    @Operation(summary = "获取当前用户信息")
    @GetMapping("/userinfo")
    public Result<Map<String, Object>> getUserInfo(@RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Result.error(401, "未提供有效的认证令牌");
        }

        String token = authHeader.substring(7);
        if (!jwtUtil.validateToken(token)) {
            return Result.error(401, "认证令牌已过期或无效");
        }

        String username = jwtUtil.getUsernameFromToken(token);
        User user = userService.getByUsername(username);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }

        Map<String, Object> userInfo = Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "realName", user.getRealName() != null ? user.getRealName() : user.getUsername(),
                "role", user.getRole() != null ? user.getRole() : "USER"
        );

        return Result.success(userInfo);
    }

    @Data
    public static class LoginRequest {
        private String username;
        private String password;
    }
}
