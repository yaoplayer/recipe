package com.recipeai.dto.auth;

import com.recipeai.domain.User;

import java.time.LocalDateTime;

public record UserView(Long id, String username, String nickname, String role, LocalDateTime createdAt) {

    public static UserView from(User user) {
        return new UserView(user.getId(), user.getUsername(), user.getNickname(), user.getRole(),
                user.getCreatedAt());
    }
}
