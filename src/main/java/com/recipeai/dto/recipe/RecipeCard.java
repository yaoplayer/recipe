package com.recipeai.dto.recipe;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record RecipeCard(
        Long id,
        String title,
        String summary,
        String cuisine,
        String difficulty,
        int prepMinutes,
        int cookMinutes,
        int totalMinutes,
        int servings,
        Integer caloriesPerServing,
        BigDecimal proteinPerServing,
        List<String> tags,
        String source,
        String aiModel,
        Long ownerId,
        String ownerName,
        boolean favorited,
        int favoriteCount,
        int viewCount,
        int likeCount,
        boolean liked,
        int commentCount,
        LocalDateTime createdAt
) {
}
