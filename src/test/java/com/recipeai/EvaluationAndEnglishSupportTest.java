package com.recipeai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.llm.DietaryRules;
import com.recipeai.llm.PromptBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 覆盖过敏原详情、英文生成语言参数/规则、模型评测接口。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EvaluationAndEnglishSupportTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode perform(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(builder).andExpect(status().is(expectedStatus)).andReturn();
        String text = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return text.isBlank() ? objectMapper.nullNode() : objectMapper.readTree(text);
    }

    private MockHttpServletRequestBuilder postJson(String url, Object body, String token) throws Exception {
        MockHttpServletRequestBuilder builder = post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private String login(String username, String password) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        return perform(postJson("/api/auth/login", body, null), 200).path("data").path("token").asText();
    }

    @Test
    void recipeDetailContainsAllergenTags() throws Exception {
        String token = login("demo", "demo123");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "番茄鸡蛋面");
        body.put("summary", "家常汤面。");
        body.put("cuisine", "家常菜");
        body.put("difficulty", "简单");
        body.put("prepMinutes", 5);
        body.put("cookMinutes", 15);
        body.put("servings", 2);
        body.put("caloriesPerServing", 420);
        body.put("tags", List.of("面食"));
        body.put("tips", List.of("面条别煮太软。"));
        body.put("ingredients", List.of(
                Map.of("name", "鸡蛋", "amount", 2, "unit", "个", "note", "打散"),
                Map.of("name", "生抽", "amount", 10, "unit", "ml", "note", ""),
                Map.of("name", "挂面", "amount", 200, "unit", "g", "note", ""),
                Map.of("name", "番茄", "amount", 2, "unit", "个", "note", "切块")));
        body.put("steps", List.of(
                Map.of("action", "番茄切块，鸡蛋打散。", "durationMinutes", 3),
                Map.of("action", "炒香番茄后加水煮开，下面条和生抽煮熟。", "durationMinutes", 10)));
        long id = perform(postJson("/api/recipes", body, token), 200).path("data").path("id").asLong();
        JsonNode detail = perform(get("/api/recipes/" + id).header("Authorization", "Bearer " + token), 200)
                .path("data");
        assertThat(detail.path("allergens").isArray()).isTrue();
        List<String> codes = new java.util.ArrayList<>();
        for (JsonNode item : detail.path("allergens")) {
            codes.add(item.path("code").asText());
            assertThat(item.path("nameEn").asText()).isNotBlank();
        }
        assertThat(codes).contains("egg", "soy", "gluten");
        assertThat(codes).doesNotContain("dairy", "fish", "peanut");
        perform(postJson("/api/recipes", body, token), 200);
    }

    @Test
    void englishGenerationLanguageRuleAndValidation() throws Exception {
        assertThat(PromptBuilder.languageRule("en")).contains("LANGUAGE REQUIREMENT").contains("English");
        assertThat(PromptBuilder.languageRule("zh")).isEmpty();
        assertThat(PromptBuilder.languageRule(null)).isEmpty();

        // 英文饮食词表：素食识别 meat / 忌口识别 peanut
        assertThat(DietaryRules.violations("Chicken breast with broccoli", List.of("素食"), List.of()))
                .isNotEmpty();
        assertThat(DietaryRules.violations("Tofu stir-fry with peanut sauce", List.of("纯素"), List.of("peanut")))
                .isNotEmpty();
        assertThat(DietaryRules.violations("Tomato scrambled eggs", List.of("素食"), List.of("peanut")))
                .isEmpty();
        assertThat(DietaryRules.violations("Spicy chili noodles", List.of("不吃辣"), List.of()))
                .isNotEmpty();

        // 语言参数只接受 zh / en
        String token = login("demo", "demo123");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idea", "番茄炒蛋");
        body.put("lang", "fr");
        perform(postJson("/api/generations", body, token), 400);

        body.put("lang", "en");
        JsonNode outcome = perform(postJson("/api/generations", body, token), 200).path("data");
        // Mock 模式下仍复用中文示例库，但请求能被正常接受并落库
        assertThat(outcome.path("status").asText()).isIn("SUCCESS", "FAILED");
    }

    @Test
    void evalAdminEndpointsRunMockAndEnforceAdmin() throws Exception {
        String adminToken = login("admin", "admin123");
        String demoToken = login("demo", "demo123");
        perform(get("/api/admin/eval/latest").header("Authorization", "Bearer " + demoToken), 403);
        perform(post("/api/admin/eval/run?provider=mock").header("Authorization", "Bearer " + demoToken), 403);

        JsonNode result = perform(post("/api/admin/eval/run?provider=mock")
                .header("Authorization", "Bearer " + adminToken), 200).path("data");
        assertThat(result.isArray()).isTrue();
        assertThat(result).hasSize(1);
        JsonNode report = result.get(0);
        assertThat(report.path("provider").asText()).isEqualTo("mock");
        assertThat(report.path("total").asInt()).isEqualTo(10);
        assertThat(report.path("tasks")).hasSize(10);
        assertThat(report.path("passRate").asDouble()).isGreaterThan(0);
        assertThat(report.path("passed").asInt()).isBetween(1, 10);

        JsonNode latest = perform(get("/api/admin/eval/latest")
                .header("Authorization", "Bearer " + adminToken), 200).path("data");
        assertThat(latest.path("mockLatest").isNull()).isFalse();
        assertThat(latest.path("mockLatest").path("total").asInt()).isEqualTo(10);
        assertThat(latest.path("realAvailable").asBoolean()).isFalse();
        assertThat(latest.path("mockAvailable").asBoolean()).isTrue();

        // 测试环境开着 mock，请求真实模型评测应被拒绝
        perform(post("/api/admin/eval/run?provider=real").header("Authorization", "Bearer " + adminToken), 400);
    }
}
