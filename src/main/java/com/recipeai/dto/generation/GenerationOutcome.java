package com.recipeai.dto.generation;

import com.recipeai.dto.recipe.RecipeDetail;

public record GenerationOutcome(
        Long recordId,
        String status,
        Long recipeId,
        RecipeDetail recipe,
        String errorMessage,
        String provider,
        String model,
        int attempts,
        long latencyMs,
        Integer promptTokens,
        Integer completionTokens
) {
}
