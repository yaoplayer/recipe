package com.recipeai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app.llm")
public class LlmProperties {
    /** true 时使用内置离线模拟器，便于无 API Key 的演示与测试。 */
    private boolean mock = true;
    private String baseUrl = "https://api.deepseek.com";
    private String apiKey = "";
    private String model = "deepseek-chat";
    private double temperature = 0.7;
    private int maxTokens = 2200;
    private int maxAttempts = 2;
    private int connectTimeoutSeconds = 10;
    private int requestTimeoutSeconds = 90;
    private boolean jsonMode = true;
    private long mockDelayMs = 650;
}
