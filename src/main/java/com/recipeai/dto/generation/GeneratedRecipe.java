package com.recipeai.dto.generation;

import java.util.List;

/** 大模型返回的菜谱 JSON 对应的内部结构，经解析与规则校验后才会写入数据库。 */
public record GeneratedRecipe(
        String title,
        String summary,
        String cuisine,
        String difficulty,
        Integer prepMinutes,
        Integer cookMinutes,
        Integer servings,
        List<String> tags,
        List<GeneratedIngredient> ingredients,
        List<GeneratedStep> steps,
        List<String> tips,
        GeneratedNutrition nutrition
) {
}
