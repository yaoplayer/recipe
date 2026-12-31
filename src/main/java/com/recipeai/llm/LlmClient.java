package com.recipeai.llm;

public interface LlmClient {

    LlmResponse chat(LlmRequest request);

    /** 生成记录中展示的调用方式，例如 mock / openai-compatible。 */
    String provider();
}
