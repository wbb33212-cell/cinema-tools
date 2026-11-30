package com.cinema.auth.dto;

import com.cinema.auth.entity.AppUser;

public record UserView(Long id, String username, String nickname, String role) {

    public static UserView from(AppUser user) {
        return new UserView(user.getId(), user.getUsername(), user.getNickname(), user.getRole());
    }
}
