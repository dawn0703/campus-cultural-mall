package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.auth.AuthDtos.LoginRequest;
import cn.edu.qhucraft.auth.AuthDtos.RegisterRequest;
import cn.edu.qhucraft.auth.AuthDtos.UserView;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Auth endpoints are deferred. No fake authentication is performed.
 * TODO(owner Zhang): wire AuthService implementation, real session login,
 * CSRF-safe logout and DB-backed user lookup.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthApiController {

    @PostMapping("/register")
    public ApiResponse<UserView> register(@Valid @RequestBody RegisterRequest request) {
        throw new NotImplementedFeature("Zhang", "用户注册");
    }

    @PostMapping("/login")
    public ApiResponse<UserView> login(@Valid @RequestBody LoginRequest request) {
        throw new NotImplementedFeature("Zhang", "用户登录");
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        throw new NotImplementedFeature("Zhang", "用户登出");
    }

    @GetMapping("/me")
    public ApiResponse<UserView> me() {
        throw new NotImplementedFeature("Zhang", "当前用户信息");
    }
}
