package com.recipeai.dto.plan;

import jakarta.validation.constraints.NotBlank;

public record ReplaceMealRequest(
        int dayNo,
        @NotBlank(message = "请指定要替换的餐次") String mealType
) {
}
