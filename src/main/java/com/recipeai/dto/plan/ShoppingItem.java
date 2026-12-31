package com.recipeai.dto.plan;

import java.math.BigDecimal;
import java.util.List;

public record ShoppingItem(
        String key,
        String name,
        BigDecimal amount,
        String unit,
        String category,
        List<String> recipes,
        boolean checked,
        boolean staple
) {
}
