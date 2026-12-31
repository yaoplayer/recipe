package com.recipeai.domain;

import lombok.Data;

@Data
public class RecipeStep {
    private Long id;
    private Long recipeId;
    private Integer stepNo;
    private String action;
    private Integer durationMinutes;
    private Integer sortOrder;
}
