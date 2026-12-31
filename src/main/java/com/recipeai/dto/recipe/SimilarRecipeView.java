package com.recipeai.dto.recipe;

import java.util.List;

/** 相似菜谱推荐项（本地算法：按食材重合、标签、菜系与热量接近度打分）。 */
public record SimilarRecipeView(
        Long id,
        String title,
        String summary,
        String cuisine,
        String difficulty,
        Integer caloriesPerServing,
        int totalMinutes,
        List<String> tags,
        List<String> sharedIngredients
) {
}
