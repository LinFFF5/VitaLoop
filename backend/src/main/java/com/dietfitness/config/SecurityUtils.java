package com.dietfitness.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户上下文工具类
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static JwtAuthenticationFilter.AuthUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof JwtAuthenticationFilter.AuthUser user) {
            return user;
        }
        return null;
    }

    public static Long currentUserId() {
        JwtAuthenticationFilter.AuthUser user = currentUser();
        return user != null ? user.userId() : null;
    }

    public static boolean isAdmin() {
        JwtAuthenticationFilter.AuthUser user = currentUser();
        return user != null && "ADMIN".equalsIgnoreCase(user.role());
    }
}
