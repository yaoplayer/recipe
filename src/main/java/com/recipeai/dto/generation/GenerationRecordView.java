package com.recipeai.dto.generation;

import java.time.LocalDateTime;

public record GenerationRecordView(
        Long id,
        GenerationRequest request,
        String status,
        Long recipeId,
        String recipeTitle,
        String provider,
        String model,
        Integer promptVersion,
        int attempts,
        long latencyMs,
        Integer promptTokens,
        Integer completionTokens,
        String errorMessage,
        LocalDateTime createdAt
) {
}
