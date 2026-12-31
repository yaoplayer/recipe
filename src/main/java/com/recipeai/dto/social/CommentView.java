package com.recipeai.dto.social;

import java.time.LocalDateTime;

public record CommentView(
        Long id,
        Long userId,
        String nickname,
        String role,
        String content,
        LocalDateTime createdAt,
        boolean canDelete
) {
}
