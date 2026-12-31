package com.recipeai.dto.social;

import com.recipeai.dto.recipe.RecipeCard;

import java.time.LocalDateTime;
import java.util.List;

public record UserProfileView(
        Long id,
        String nickname,
        String role,
        LocalDateTime createdAt,
        int recipeCount,
        int followerCount,
        int followingCount,
        boolean following,
        boolean self,
        List<RecipeCard> recipes
) {
}
