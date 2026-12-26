package com.dietfitness.config;

import com.dietfitness.entity.SysUser;
import com.dietfitness.repository.SysUserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动初始化：将种子 SQL 中的 {noop} 演示密码规范化为当前 PasswordEncoder 密文
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final SysUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(SysUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        List<SysUser> users = userRepository.findAll();
        for (SysUser user : users) {
            String pwd = user.getPassword();
            if (pwd != null && pwd.startsWith("{noop}")) {
                String raw = pwd.substring("{noop}".length());
                user.setPassword(passwordEncoder.encode(raw));
                userRepository.save(user);
            }
        }
    }
}
