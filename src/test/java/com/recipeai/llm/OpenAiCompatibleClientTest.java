package com.recipeai.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.config.LlmProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiCompatibleClientTest {

    private HttpServer server;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<String> lastAuthorization = new AtomicReference<>();
    private final AtomicReference<String> lastPath = new AtomicReference<>();

    @BeforeEach
    void startStubServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            lastAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            lastPath.set(exchange.getRequestURI().getPath());
            byte[] response = """
                    {"id":"cmpl-test","model":"stub-model","choices":[{"index":0,
                    "message":{"role":"assistant","content":"{\\"title\\":\\"番茄炒蛋\\"}"},
                    "finish_reason":"stop"}],"usage":{"prompt_tokens":123,"completion_tokens":45}}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(response);
            }
        });
        server.createContext("/fail/chat/completions", exchange -> {
            byte[] response = "{\"error\":{\"message\":\"upstream exploded\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(500, response.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(response);
            }
        });
        server.start();
    }

    @AfterEach
    void stopStubServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private LlmProperties properties(String basePath) {
        LlmProperties properties = new LlmProperties();
        properties.setMock(false);
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + basePath);
        properties.setApiKey("sk-test-secret");
        properties.setModel("stub-model");
        properties.setJsonMode(true);
        properties.setConnectTimeoutSeconds(3);
        properties.setRequestTimeoutSeconds(5);
        return properties;
    }

    @Test
    void sendsOpenAiCompatibleRequestAndParsesUsageAndContent() throws Exception {
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(properties("/v1/"), objectMapper);

        LlmResponse response = client.chat(new LlmRequest(
                List.of(new LlmMessage("system", "你是厨师"), new LlmMessage("user", "做一道番茄炒蛋")),
                0.35, 1024, true, null));

        assertThat(lastPath.get()).isEqualTo("/v1/chat/completions");
        assertThat(lastAuthorization.get()).isEqualTo("Bearer sk-test-secret");
        JsonNode sent = objectMapper.readTree(lastBody.get());
        assertThat(sent.path("model").asText()).isEqualTo("stub-model");
        assertThat(sent.path("temperature").asDouble()).isEqualTo(0.35);
        assertThat(sent.path("max_tokens").asInt()).isEqualTo(1024);
        assertThat(sent.path("stream").asBoolean()).isFalse();
        assertThat(sent.path("response_format").path("type").asText()).isEqualTo("json_object");
        assertThat(sent.path("messages")).hasSize(2);
        assertThat(sent.path("messages").get(0).path("role").asText()).isEqualTo("system");
        assertThat(sent.path("messages").get(1).path("content").asText()).isEqualTo("做一道番茄炒蛋");

        assertThat(response.content()).isEqualTo("{\"title\":\"番茄炒蛋\"}");
        assertThat(response.model()).isEqualTo("stub-model");
        assertThat(response.promptTokens()).isEqualTo(123);
        assertThat(response.completionTokens()).isEqualTo(45);
        assertThat(client.provider()).isEqualTo("openai-compatible");
    }

    @Test
    void surfacesUpstreamErrorsAsLlmExceptionWithoutLeakingTheApiKey() {
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(properties("/fail"), objectMapper);

        assertThatThrownBy(() -> client.chat(new LlmRequest(List.of(new LlmMessage("user", "hi")),
                0.7, 100, true, null)))
                .isInstanceOf(LlmException.class)
                .hasMessageContaining("HTTP 500")
                .hasMessageContaining("upstream exploded")
                .hasMessageNotContaining("sk-test-secret");
    }

    @Test
    void acceptsAFullChatCompletionsEndpointAsBaseUrl() {
        LlmProperties properties = properties("/v1/chat/completions");
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(properties, objectMapper);

        LlmResponse response = client.chat(new LlmRequest(List.of(new LlmMessage("user", "hi")),
                0.7, 100, true, null));

        assertThat(lastPath.get()).isEqualTo("/v1/chat/completions");
        assertThat(response.content()).contains("番茄炒蛋");
    }
}
