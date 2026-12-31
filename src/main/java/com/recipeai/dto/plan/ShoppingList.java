package com.recipeai.dto.plan;

import java.util.List;

public record ShoppingList(
        Long planId,
        String planName,
        int servings,
        int days,
        int totalItems,
        int checkedItems,
        List<ShoppingCategory> categories
) {
}
