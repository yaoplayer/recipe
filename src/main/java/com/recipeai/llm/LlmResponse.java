package com.recipeai.llm;

public record LlmResponse(
        String content,
        String model,
        Integer promptTokens,
        Integer completionTokens
) {
}
