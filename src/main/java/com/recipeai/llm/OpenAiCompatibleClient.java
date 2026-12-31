package com.recipeai.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.config.LlmProperties;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 调用兼容 OpenAI Chat Completions 协议的大模型服务（DeepSeek、通义千问兼容模式、
 * Moonshot、OpenAI 等）。密钥只从配置读取，不写入日志与数据库。
 */
public class OpenAiCompatibleClient implements LlmClient {

    private final LlmProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAiCompatibleClient(LlmProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, properties.getConnectTimeoutSeconds())))
                .build();
    }

    @Override
    public LlmResponse chat(LlmRequest request) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", properties.getModel());
        payload.put("messages", request.messages());
        payload.put("temperature", request.temperature());
        payload.put("max_tokens", request.maxTokens());
        payload.put("stream", false);
        if (request.jsonMode() && properties.isJsonMode()) {
            payload.put("response_format", Map.of("type", "json_object"));
        }
        try {
            String body = objectMapper.writeValueAsString(payload);
            HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(chatUrl()))
                    .timeout(Duration.ofSeconds(Math.max(1, properties.getRequestTimeoutSeconds())))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + properties.getApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(httpRequest,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new LlmException("大模型服务返回 HTTP " + response.statusCode() + "："
                        + shorten(response.body(), 240));
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull()
                    || contentNode.asText().isBlank()) {
                throw new LlmException("大模型返回内容为空，可能触发了内容安全策略或达到 token 上限");
            }
            JsonNode usage = root.path("usage");
            Integer promptTokens = usage.path("prompt_tokens").isNumber()
                    ? usage.path("prompt_tokens").asInt() : null;
            Integer completionTokens = usage.path("completion_tokens").isNumber()
                    ? usage.path("completion_tokens").asInt() : null;
            String model = root.path("model").isTextual() ? root.path("model").asText() : properties.getModel();
            return new LlmResponse(contentNode.asText(), model, promptTokens, completionTokens);
        } catch (LlmException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("调用大模型被中断", e);
        } catch (Exception e) {
            throw new LlmException("调用大模型失败：" + shorten(e.getMessage(), 200), e);
        }
    }

    private String chatUrl() {
        String base = properties.getBaseUrl() == null ? "" : properties.getBaseUrl().trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.endsWith("/chat/completions")) {
            return base;
        }
        return base + "/chat/completions";
    }

    private String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        String singleLine = text.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= max ? singleLine : singleLine.substring(0, max) + "…";
    }

    @Override
    public String provider() {
        return "openai-compatible";
    }
}
