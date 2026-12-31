package com.recipeai.dto.plan;

import java.util.List;

public record ShoppingCategory(String name, List<ShoppingItem> items) {
}
