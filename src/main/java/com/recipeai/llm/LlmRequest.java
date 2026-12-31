package com.recipeai.llm;

import com.recipeai.dto.generation.GenerationRequest;

import java.util.List;

public record LlmRequest(
        List<LlmMessage> messages,
        double temperature,
        int maxTokens,
        boolean jsonMode,
        GenerationRequest generation
) {
}
