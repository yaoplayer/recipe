package com.recipeai.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.config.LlmProperties;
import com.recipeai.dto.generation.GeneratedRecipe;

public class MockLlmClient implements LlmClient {

    private final MockRecipeComposer composer;
    private final ObjectMapper objectMapper;
    private final LlmProperties properties;

    public MockLlmClient(MockRecipeComposer composer, ObjectMapper objectMapper, LlmProperties properties) {
        this.composer = composer;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @Override
    public LlmResponse chat(LlmRequest request) {
        sleep(properties.getMockDelayMs());
        GeneratedRecipe recipe = composer.compose(request.generation());
        try {
            String json = objectMapper.writeValueAsString(recipe);
            int promptChars = request.messages().stream()
                    .mapToInt(message -> message.content() == null ? 0 : message.content().length()).sum();
            int promptTokens = Math.max(1, promptChars / 2);
            int completionTokens = Math.max(1, json.length() / 2);
            return new LlmResponse(json, "mock-chef-v1", promptTokens, completionTokens);
        } catch (JsonProcessingException e) {
            throw new LlmException("离线模拟器生成 JSON 失败", e);
        }
    }

    @Override
    public String provider() {
        return "mock";
    }

    private void sleep(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
