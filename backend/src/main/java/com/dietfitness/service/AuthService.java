package com.dietfitness.service;

import com.dietfitness.common.BusinessException;
import com.dietfitness.config.JwtUtil;
import com.dietfitness.dto.AuthDtos.*;
import com.dietfitness.entity.DietitianProfile;
import com.dietfitness.entity.SysUser;
import com.dietfitness.repository.DietitianProfileRepository;
import com.dietfitness.repository.SysUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final SysUserRepository userRepository;
    private final DietitianProfileRepository dietitianProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(
            SysUserRepository userRepository,
            DietitianProfileRepository dietitianProfileRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil
    ) {
        this.userRepository = userRepository;
        this.dietitianProfileRepository = dietitianProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public AuthResponse login(LoginRequest req) {
        SysUser user = userRepository.findByUsername(req.username().trim())
                .orElseThrow(() -> new BusinessException(401, "用户名或密码错误"));
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(403, "账号已被禁用，请联系管理员");
        }
        if (!passwordEncoder.matches(req.password(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        return new AuthResponse(token, toView(user));
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String username = req.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("用户名已存在，请换一个");
        }
        String role = "DIETITIAN".equalsIgnoreCase(req.role()) ? "DIETITIAN" : "USER";

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setNickname(req.nickname().trim());
        user.setRole(role);
        user.setStatus(1);
        user = userRepository.save(user);

        if ("DIETITIAN".equals(role)) {
            DietitianProfile dp = new DietitianProfile();
            dp.setUserId(user.getId());
            dp.setRealName(req.nickname().trim());
            dp.setCertNo(req.certNo() != null && !req.certNo().isBlank() ? req.certNo().trim() : "PENDING-CERT");
            dp.setSpecialty(req.specialty() != null && !req.specialty().isBlank() ? req.specialty().trim() : "综合营养与体重管理");
            dp.setBio(req.bio());
            dp.setAuditStatus("PENDING");
            dietitianProfileRepository.save(dp);
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        return new AuthResponse(token, toView(user));
    }

    public UserView getUserView(Long userId) {
        SysUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(404, "用户不存在"));
        return toView(user);
    }

    public static UserView toView(SysUser user) {
        return new UserView(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getRole(),
                user.getEmail(),
                user.getPhone(),
                user.getStatus()
        );
    }
}
