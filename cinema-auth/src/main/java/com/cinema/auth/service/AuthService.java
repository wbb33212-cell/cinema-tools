package com.cinema.auth.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.cinema.auth.config.JwtProperties;
import com.cinema.auth.dto.AuthResponse;
import com.cinema.auth.dto.LoginRequest;
import com.cinema.auth.dto.RegisterRequest;
import com.cinema.auth.dto.UserView;
import com.cinema.auth.entity.AppUser;
import com.cinema.auth.mapper.AppUserMapper;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.common.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AppUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final JwtProperties jwtProperties;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        Long exists = userMapper.selectCount(Wrappers.lambdaQuery(AppUser.class)
                .eq(AppUser::getUsername, request.username()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.USERNAME_TAKEN, "用户名已被占用");
        }
        AppUser user = new AppUser();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setNickname(request.nickname() == null || request.nickname().isBlank()
                ? request.username() : request.nickname());
        user.setRole("USER");
        user.setStatus(1);
        userMapper.insert(user);
        return issueToken(user);
    }

    public AuthResponse login(LoginRequest request) {
        AppUser user = userMapper.selectOne(Wrappers.lambdaQuery(AppUser.class)
                .eq(AppUser::getUsername, request.username()));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.LOGIN_FAILED, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        return issueToken(user);
    }

    public UserView me(long userId) {
        AppUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户不存在");
        }
        return UserView.from(user);
    }

    private AuthResponse issueToken(AppUser user) {
        String token = jwtUtil.createToken(user.getId(), user.getUsername(), user.getRole(), jwtProperties.ttl());
        return new AuthResponse(token, UserView.from(user));
    }
}
