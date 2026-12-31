package com.recipeai.domain;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class PromptTemplate {
    private Long id;
    private String name;
    private String systemPrompt;
    private String userPromptTemplate;
    private BigDecimal temperature;
    private Integer maxTokens;
    private Integer isActive;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
