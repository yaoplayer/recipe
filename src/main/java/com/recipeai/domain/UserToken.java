package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserToken {
    private String token;
    private Long userId;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
