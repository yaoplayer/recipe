package com.recipeai.dto.auth;

public record AuthResponse(String token, UserView user) {
}
