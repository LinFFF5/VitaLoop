package com.dietfitness.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record LoginRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password
    ) {}

    public record RegisterRequest(
            @NotBlank(message = "用户名不能为空") @Size(min = 3, max = 30, message = "用户名长度需为3~30位") String username,
            @NotBlank(message = "密码不能为空") @Size(min = 6, max = 40, message = "密码至少6位") String password,
            @NotBlank(message = "昵称不能为空") String nickname,
            String role,
            String certNo,
            String specialty,
            String bio
    ) {}

    public record UserView(
            Long id,
            String username,
            String nickname,
            String role,
            String email,
            String phone,
            Integer status
    ) {}

    public record AuthResponse(
            String token,
            UserView user
    ) {}
}
