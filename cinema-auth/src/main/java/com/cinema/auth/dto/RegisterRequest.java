package com.cinema.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{3,20}", message = "用户名为 3-20 位字母、数字或下划线") String username,
        @NotBlank @Size(min = 6, max = 32, message = "密码长度为 6-32 位") String password,
        @Size(max = 32) String nickname) {
}
