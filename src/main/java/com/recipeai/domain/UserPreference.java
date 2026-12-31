package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserPreference {
    private Long userId;
    private String cuisine;
    private String taste;
    private String difficulty;
    private String mealType;
    private Integer servings;
    private Integer maxCalories;
    private Integer maxMinutes;
    private String dietary;
    private String avoid;
    private String extra;
    private LocalDateTime updatedAt;
}
