package com.recipeai.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.llm.LlmClient;
import com.recipeai.llm.MockLlmClient;
import com.recipeai.llm.MockRecipeComposer;
import com.recipeai.llm.OpenAiCompatibleClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class LlmConfiguration {

    private final LlmProperties properties;
    private final ObjectMapper objectMapper;
    private final MockRecipeComposer mockRecipeComposer;

    @Bean
    public MockLlmClient mockLlmClient() {
        // 独立注册：游客预览生成专用（不消耗真实模型额度，防止无鉴权刷接口烧 Key）
        return new MockLlmClient(mockRecipeComposer, objectMapper, properties);
    }

    @Bean
    public LlmClient llmClient(MockLlmClient mockLlmClient) {
        boolean missingKey = properties.getApiKey() == null || properties.getApiKey().isBlank();
        if (properties.isMock() || missingKey) {
            if (!properties.isMock() && missingKey) {
                log.warn("app.llm.mock=false 但未配置 LLM_API_KEY，已回退到离线模拟模式");
            }
            log.info("LLM 调用模式：mock（离线演示 / 测试，不产生真实模型费用）");
            return mockLlmClient;
        }
        log.info("LLM 调用模式：openai-compatible，baseUrl={}，model={}",
                properties.getBaseUrl(), properties.getModel());
        return new OpenAiCompatibleClient(properties, objectMapper);
    }
}
