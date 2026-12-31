package com.recipeai.dto.plan;

import java.util.List;

public record PlanMeal(
        String mealType,
        Long recipeId,
        String recipeTitle,
        String cuisine,
        String difficulty,
        Integer caloriesPerServing,
        int totalMinutes,
        int servings,
        List<String> tags
) {
}
