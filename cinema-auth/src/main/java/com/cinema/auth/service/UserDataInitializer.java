package com.cinema.auth.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.cinema.auth.entity.AppUser;
import com.cinema.auth.mapper.AppUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserDataInitializer implements ApplicationRunner {

    private final AppUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createIfAbsent("admin", "admin123", "管理员", "ADMIN");
        createIfAbsent("demo", "demo123", "演示用户", "USER");
    }

    private void createIfAbsent(String username, String password, String nickname, String role) {
        Long exists = userMapper.selectCount(Wrappers.lambdaQuery(AppUser.class)
                .eq(AppUser::getUsername, username));
        if (exists != null && exists > 0) {
            return;
        }
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setNickname(nickname);
        user.setRole(role);
        user.setStatus(1);
        userMapper.insert(user);
        log.info("created demo account: {} / {}", username, password);
    }
}
