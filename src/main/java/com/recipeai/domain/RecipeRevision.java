package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RecipeRevision {
    private Long id;
    private Long sourceRecipeId;
    private Long newRecipeId;
    private Long userId;
    private String instruction;
    private String status;
    private String provider;
    private String model;
    private Integer attempts;
    private Long latencyMs;
    private Integer promptTokens;
    private Integer completionTokens;
    private String errorMessage;
    private LocalDateTime createdAt;

    /** 关联查询得到的原菜谱标题，不存库。 */
    private String sourceTitle;

    /** 关联查询得到的改写产物标题，不存库。 */
    private String newTitle;
}
