package com.cinema.common.security;

public record JwtUser(long userId, String username, String role) {
}
