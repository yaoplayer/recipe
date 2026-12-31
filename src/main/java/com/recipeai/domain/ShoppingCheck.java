package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ShoppingCheck {
    private Long id;
    private Long planId;
    private String itemKey;
    private Integer checked;
    private LocalDateTime updatedAt;
}
