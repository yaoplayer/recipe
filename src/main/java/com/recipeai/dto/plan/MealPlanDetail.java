package com.recipeai.dto.plan;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record MealPlanDetail(
        Long id,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        int days,
        int servings,
        Integer targetCalories,
        String cuisine,
        List<String> dietary,
        List<String> avoid,
        LocalDateTime createdAt,
        int totalMeals,
        List<PlanDay> planDays
) {
}
