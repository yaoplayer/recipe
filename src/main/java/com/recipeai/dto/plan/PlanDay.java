package com.recipeai.dto.plan;

import java.time.LocalDate;
import java.util.List;

public record PlanDay(
        int dayNo,
        LocalDate date,
        int totalCalories,
        double totalProtein,
        double totalFat,
        double totalCarbs,
        List<PlanMeal> meals
) {
}
