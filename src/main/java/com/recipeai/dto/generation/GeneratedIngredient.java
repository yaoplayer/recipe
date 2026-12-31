package com.recipeai.dto.generation;

import java.math.BigDecimal;

public record GeneratedIngredient(String name, BigDecimal amount, String unit, String note) {
}
