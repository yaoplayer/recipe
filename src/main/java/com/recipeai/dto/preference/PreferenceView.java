package com.recipeai.dto.preference;

import java.time.LocalDateTime;
import java.util.List;

public record PreferenceView(
        String cuisine,
        String taste,
        String difficulty,
        String mealType,
        Integer servings,
        Integer maxCalories,
        Integer maxMinutes,
        List<String> dietary,
        List<String> avoid,
        String extra,
        LocalDateTime updatedAt
) {
}
