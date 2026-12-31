package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class GenerationRecord {
    private Long id;
    private Long userId;
    private String requestJson;
    private String status;
    private Long recipeId;
    private String provider;
    private String model;
    private Integer promptVersion;
    private Integer attempts;
    private Long latencyMs;
    private Integer promptTokens;
    private Integer completionTokens;
    private String errorMessage;
    private String rawExcerpt;
    private LocalDateTime createdAt;

    /** 关联查询得到的菜谱标题，不存库。 */
    private String recipeTitle;
}
