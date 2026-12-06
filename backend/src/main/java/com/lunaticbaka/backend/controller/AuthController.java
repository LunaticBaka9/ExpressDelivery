package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.AuthContext;
import com.lunaticbaka.backend.auth.AuthInterceptor;
import com.lunaticbaka.backend.auth.AuthSession;
import com.lunaticbaka.backend.auth.AuthTokenService;
import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证与个人中心控制器：提供登录、登出、当前身份查询及个人信息/密码修改
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthTokenService authTokenService;

    @Data
    public static class RegisterRequest {
        @NotBlank(message = "用户名不能为空")
        private String username;
        @NotBlank(message = "密码不能为空")
        private String password;
        @NotBlank(message = "手机号不能为空")
        private String phone;
        private String role;
        private String address;
        private String signature;
    }

    @Data
    public static class LoginRequest {
        @NotBlank(message = "用户名不能为空")
        private String username;
        @NotBlank(message = "密码不能为空")
        private String password;
    }

    @Data
    public static class UpdateProfileRequest {
        private String phone;
        private String address;
        private Double coordX;
        private Double coordY;
        private String signature;
        private String avatar;
        private String oldPassword;
        private String newPassword;
    }

    @PostMapping("/register")
    public Result<Map<String, Object>> register(@Valid @RequestBody RegisterRequest request) {
        return Result.success("注册成功", authTokenService.register(
                request.getUsername(),
                request.getPassword(),
                request.getPhone(),
                request.getRole(),
                request.getAddress(),
                request.getSignature()
        ));
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest request) {
        return Result.success("登录成功", authTokenService.login(request.getUsername(), request.getPassword()));
    }

    @PostMapping("/logout")
    @RequireRoles
    public Result<Void> logout(HttpServletRequest request) {
        authTokenService.logout(AuthInterceptor.extractToken(request));
        return Result.success("已退出登录", null);
    }

    @GetMapping("/me")
    @RequireRoles
    public Result<Map<String, Object>> me() {
        AuthSession session = requireSession();
        return Result.success(authTokenService.getCurrentProfile(session.userId()));
    }

    @PutMapping("/profile")
    @RequireRoles
    public Result<Map<String, Object>> updateProfile(@RequestBody UpdateProfileRequest req) {
        AuthSession session = requireSession();
        Map<String, Object> updated = authTokenService.updateProfile(
                session.userId(),
                req.getPhone(),
                req.getAddress(),
                req.getCoordX(),
                req.getCoordY(),
                req.getSignature(),
                req.getAvatar(),
                req.getOldPassword(),
                req.getNewPassword()
        );
        return Result.success("个人资料已更新", updated);
    }

    private AuthSession requireSession() {
        AuthSession session = AuthContext.get();
        if (session == null) {
            throw new BusinessException(401, "未登录或会话已过期");
        }
        return session;
    }
}
