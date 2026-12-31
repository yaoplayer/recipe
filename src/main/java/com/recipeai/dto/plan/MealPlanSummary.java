package com.recipeai.dto.plan;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record MealPlanSummary(
        Long id,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        int days,
        int servings,
        Integer targetCalories,
        LocalDateTime createdAt
) {
}
