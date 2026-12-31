package com.recipeai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.llm.LlmRequest;
import com.recipeai.support.ScriptedLlmClient;
import com.recipeai.support.ScriptedLlmConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:recipeai_retry;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE",
        "app.seed.enabled=false",
        "app.llm.mock-delay-ms=0"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ScriptedLlmConfig.class)
class GenerationRetryIntegrationTest {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ScriptedLlmClient scriptedLlmClient;

    @BeforeEach
    void resetScript() {
        scriptedLlmClient.reset();
    }

    private JsonNode perform(MockHttpServletRequestBuilder builder, int status) throws Exception {
        MvcResult result = mockMvc.perform(builder).andExpect(status().is(status)).andReturn();
        String text = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return text.isBlank() ? objectMapper.nullNode() : objectMapper.readTree(text);
    }

    private String register() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "retry" + COUNTER.incrementAndGet() + Long.toString(System.nanoTime(), 36));
        body.put("password", "secret123");
        body.put("nickname", "重试测试用户");
        JsonNode response = perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(body)), 200);
        return response.path("data").path("token").asText();
    }

    @Test
    void invalidModelOutputIsRepairedWithFeedbackAndSucceedsOnSecondAttempt() throws Exception {
        String token = register();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idea", "番茄炒蛋");
        body.put("avoid", List.of("花生"));
        body.put("difficulty", "简单");
        body.put("servings", 2);
        body.put("maxCalories", 400);
        body.put("maxMinutes", 30);
        body.put("dietary", List.of());

        JsonNode outcome = perform(post("/api/generations").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(body)), 200)
                .path("data");

        assertThat(outcome.path("status").asText()).isEqualTo("SUCCESS");
        assertThat(outcome.path("attempts").asInt()).isEqualTo(2);
        assertThat(outcome.path("provider").asText()).isEqualTo("scripted-test");
        assertThat(outcome.path("model").asText()).isEqualTo("scripted-chef");
        assertThat(outcome.path("promptTokens").asInt()).isEqualTo(24);
        assertThat(outcome.path("completionTokens").asInt()).isEqualTo(16);
        assertThat(outcome.path("recipe").path("title").asText()).isEqualTo("番茄炒蛋");
        assertThat(outcome.path("recipe").path("servings").asInt()).isEqualTo(2);

        assertThat(scriptedLlmClient.callCount()).isEqualTo(2);
        List<LlmRequest> requests = scriptedLlmClient.requests();
        assertThat(requests.get(0).messages()).hasSize(2);
        assertThat(requests.get(1).messages()).hasSize(4);
        assertThat(requests.get(1).messages().get(2).role()).isEqualTo("assistant");
        assertThat(requests.get(1).messages().get(2).content()).contains("花生");
        String repairPrompt = requests.get(1).messages().get(3).content();
        assertThat(repairPrompt).contains("忌口食材「花生」").contains("用餐人数应为 2 人份")
                .contains("请逐条修正").contains("只输出一个合法 JSON 对象");

        JsonNode history = perform(get("/api/generations").param("page", "1").param("size", "10")
                .header("Authorization", "Bearer " + token), 200).path("data");
        assertThat(history.path("total").asLong()).isEqualTo(1);
        JsonNode record = history.path("items").get(0);
        assertThat(record.path("status").asText()).isEqualTo("SUCCESS");
        assertThat(record.path("attempts").asInt()).isEqualTo(2);
        assertThat(record.path("recipeTitle").asText()).isEqualTo("番茄炒蛋");
    }
}
