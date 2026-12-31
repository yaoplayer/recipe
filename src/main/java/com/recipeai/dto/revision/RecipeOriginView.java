package com.recipeai.dto.revision;

import java.time.LocalDateTime;

public record RecipeOriginView(
        Long sourceRecipeId,
        String sourceTitle,
        String instruction,
        LocalDateTime createdAt
) {
}
