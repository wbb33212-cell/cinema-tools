package com.cinema.auth.dto;

public record AuthResponse(String token, UserView user) {
}
