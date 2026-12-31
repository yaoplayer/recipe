package com.recipeai.dto.stats;

import com.recipeai.dto.recipe.RecipeCard;

import java.util.List;

public record StatsOverview(
        long recipeTotal,
        long myRecipeTotal,
        long favoriteTotal,
        long generationTotal,
        long generationSuccess,
        long generationFailed,
        double successRate,
        long avgLatencyMs,
        Long userTotal,
        List<RecipeCard> recentRecipes,
        List<NameCount> cuisineDistribution,
        List<DailyCount> generationTrend
) {
}
