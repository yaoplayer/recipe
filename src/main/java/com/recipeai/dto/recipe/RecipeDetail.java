package com.recipeai.dto.recipe;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record RecipeDetail(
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
        BigDecimal fatPerServing,
        BigDecimal carbsPerServing,
        List<String> tags,
        List<String> tips,
        String source,
        String aiModel,
        Long ownerId,
        String ownerName,
        boolean favorited,
        int favoriteCount,
        int viewCount,
        boolean editable,
        List<IngredientView> ingredients,
        List<StepView> steps,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        NutritionAudit nutritionAudit,
        int likeCount,
        boolean liked,
        int commentCount,
        List<AllergenView> allergens
) {
}
