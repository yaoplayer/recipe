package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class MealPlan {
    private Long id;
    private Long userId;
    private String name;
    private LocalDate startDate;
    private Integer days;
    private Integer servings;
    private Integer targetCalories;
    private String cuisine;
    private String dietary;
    private String avoid;
    private LocalDateTime createdAt;
}
