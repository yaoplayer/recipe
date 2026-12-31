package com.recipeai.domain;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class RecipeIngredient {
    private Long id;
    private Long recipeId;
    private String name;
    private BigDecimal amount;
    private String unit;
    private String note;
    private Integer sortOrder;
}
