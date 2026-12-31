package com.recipeai.dto.recipe;

import java.math.BigDecimal;

public record IngredientView(Long id, String name, BigDecimal amount, String unit, String note) {
}
