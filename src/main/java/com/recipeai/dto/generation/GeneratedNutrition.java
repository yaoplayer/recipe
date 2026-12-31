package com.recipeai.dto.generation;

import java.math.BigDecimal;

public record GeneratedNutrition(
        Integer caloriesPerServing,
        BigDecimal proteinPerServing,
        BigDecimal fatPerServing,
        BigDecimal carbsPerServing
) {
}
