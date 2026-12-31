package com.recipeai.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.llm.MockRecipeComposer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class ScriptedLlmConfig {

    @Bean
    @Primary
    public ScriptedLlmClient scriptedLlmClient(ObjectMapper objectMapper, MockRecipeComposer composer) {
        return new ScriptedLlmClient(objectMapper, composer);
    }
}
