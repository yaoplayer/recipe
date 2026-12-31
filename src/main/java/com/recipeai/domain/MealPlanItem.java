package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDate;

@Data
public class MealPlanItem {
    private Long id;
    private Long planId;
    private Integer dayNo;
    private LocalDate mealDate;
    private String mealType;
    private Long recipeId;
    private Integer servings;
    private Integer sortOrder;
}
