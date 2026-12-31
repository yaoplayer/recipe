package com.recipeai.dto.prompt;

import com.recipeai.domain.PromptTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PromptView(
        Long id,
        String name,
        String systemPrompt,
        String userPromptTemplate,
        BigDecimal temperature,
        Integer maxTokens,
        Integer version,
        LocalDateTime updatedAt
) {

    public static PromptView from(PromptTemplate t) {
        return new PromptView(t.getId(), t.getName(), t.getSystemPrompt(), t.getUserPromptTemplate(),
                t.getTemperature(), t.getMaxTokens(), t.getVersion(), t.getUpdatedAt());
    }
}
