package com.recipeai.dto.match;

import java.util.List;

public record IngredientMatchItem(
        Long recipeId,
        String title,
        String summary,
        String cuisine,
        String difficulty,
        int totalMinutes,
        int servings,
        Integer caloriesPerServing,
        List<String> tags,
        String source,
        int matchPercent,
        int matchedCount,
        int totalMainIngredients,
        List<String> matchedIngredients,
        List<String> missingIngredients
) {
}
