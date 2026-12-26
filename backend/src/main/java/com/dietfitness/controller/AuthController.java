package com.dietfitness.controller;

import com.dietfitness.common.ApiResponse;
import com.dietfitness.config.SecurityUtils;
import com.dietfitness.dto.AuthDtos.*;
import com.dietfitness.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, String>> health() {
        return ApiResponse.ok(Map.of("status", "UP", "service", "health-diet-fitness-backend"));
    }

    @PostMapping("/auth/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ApiResponse.ok("登录成功", authService.login(req));
    }

    @PostMapping("/auth/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ApiResponse.ok("注册成功", authService.register(req));
    }

    @GetMapping("/auth/me")
    public ApiResponse<UserView> me() {
        return ApiResponse.ok(authService.getUserView(SecurityUtils.currentUserId()));
    }
}
