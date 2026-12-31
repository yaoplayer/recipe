package com.recipeai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.llm.DietaryRules;
import com.recipeai.llm.PromptDefaults;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    /* ------------------------------------------------------------------ */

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

    private MockHttpServletRequestBuilder putJson(String url, Object body, String token) throws Exception {
        return put(url).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(body))
                .header("Authorization", "Bearer " + token);
    }

    private JsonNode registerUser(String prefix) throws Exception {
        int n = COUNTER.incrementAndGet();
        String username = prefix + n + Long.toString(System.nanoTime(), 36);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", "secret123");
        body.put("nickname", "测试厨友" + n);
        JsonNode response = perform(postJson("/api/auth/register", body, null), 200);
        assertThat(response.path("code").asInt()).isEqualTo(200);
        assertThat(response.path("data").path("token").asText()).isNotBlank();
        return response.path("data");
    }

    private JsonNode login(String username, String password) throws Exception {
        return perform(postJson("/api/auth/login", Map.of("username", username, "password", password), null), 200)
                .path("data");
    }

    private Map<String, Object> manualRecipeBody(String title) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("summary", "集成测试用来验证手动录入与编辑流程的菜谱。");
        body.put("cuisine", "家常菜");
        body.put("difficulty", "简单");
        body.put("prepMinutes", 5);
        body.put("cookMinutes", 12);
        body.put("servings", 2);
        body.put("caloriesPerServing", 260);
        body.put("proteinPerServing", 20.5);
        body.put("fatPerServing", 12.0);
        body.put("carbsPerServing", 16.0);
        body.put("tags", List.of("家常菜", "集成测试"));
        body.put("tips", List.of("豆腐先焯水可以去除豆腥味。"));
        body.put("ingredients", List.of(
                Map.of("name", "北豆腐", "amount", 400, "unit", "g", "note", "切块"),
                Map.of("name", "生抽", "amount", 10, "unit", "ml", "note", "")));
        body.put("steps", List.of(
                Map.of("action", "北豆腐切块，放入沸水中焯 1 分钟。", "durationMinutes", 3),
                Map.of("action", "加生抽小火烧至入味，收汁即可。", "durationMinutes", 8)));
        return body;
    }

    /* ------------------------------------------------------------------ */

    @Test
    void unauthenticatedRequestsReceiveJson401AndHealthIsPublic() throws Exception {
        // 游客模式：未登录的菜谱库只读浏览返回 200（无个性化数据）；
        // 仍然需要登录的接口（如个人收藏/生成）保持 401 JSON 响应。
        JsonNode guestView = perform(get("/api/recipes"), 200);
        assertThat(guestView.path("code").asInt()).isEqualTo(200);
        JsonNode unauthorized = perform(get("/api/favorites"), 401);
        assertThat(unauthorized.path("code").asInt()).isEqualTo(401);
        assertThat(unauthorized.path("message").asText()).contains("登录");

        JsonNode health = perform(get("/api/health"), 200).path("data");
        assertThat(health.path("status").asText()).isEqualTo("UP");
        assertThat(health.path("mock").asBoolean()).isTrue();
        assertThat(health.path("model").asText()).isEqualTo("mock-chef-v1");
    }

    @Test
    void registerLoginMeLogoutAndRoleProtectionFlow() throws Exception {
        JsonNode registered = registerUser("auth");
        String token = registered.path("token").asText();
        String username = registered.path("user").path("username").asText();
        assertThat(registered.path("user").path("role").asText()).isEqualTo("USER");

        JsonNode me = perform(get("/api/auth/me").header("Authorization", "Bearer " + token), 200);
        assertThat(me.path("data").path("username").asText()).isEqualTo(username);

        Map<String, Object> duplicate = new LinkedHashMap<>();
        duplicate.put("username", username);
        duplicate.put("password", "another-pass");
        duplicate.put("nickname", "重复用户");
        JsonNode conflict = perform(postJson("/api/auth/register", duplicate, null), 409);
        assertThat(conflict.path("message").asText()).contains("已被占用");

        JsonNode wrongPassword = perform(postJson("/api/auth/login",
                Map.of("username", username, "password", "not-the-password"), null), 401);
        assertThat(wrongPassword.path("message").asText()).contains("用户名或密码错误");

        JsonNode forbidden = perform(get("/api/admin/prompt").header("Authorization", "Bearer " + token), 403);
        assertThat(forbidden.path("code").asInt()).isEqualTo(403);

        perform(post("/api/auth/logout").header("Authorization", "Bearer " + token), 200);
        perform(get("/api/auth/me").header("Authorization", "Bearer " + token), 401);
    }

    @Test
    void manualRecipeCrudFavoriteExportAndOwnershipFlow() throws Exception {
        JsonNode alice = registerUser("crud");
        String tokenAlice = alice.path("token").asText();
        long aliceId = alice.path("user").path("id").asLong();
        String aliceNickname = alice.path("user").path("nickname").asText();

        Map<String, Object> body = manualRecipeBody("测试红烧豆腐");
        JsonNode createResponse = perform(postJson("/api/recipes", body, tokenAlice), 200).path("data");
        long recipeId = createResponse.path("id").asLong();
        assertThat(recipeId).isPositive();
        assertThat(createResponse.path("title").asText()).isEqualTo("测试红烧豆腐");
        assertThat(createResponse.path("source").asText()).isEqualTo("MANUAL");
        assertThat(createResponse.path("editable").asBoolean()).isTrue();
        assertThat(createResponse.path("ownerName").asText()).isEqualTo(aliceNickname);
        assertThat(createResponse.path("ingredients")).hasSize(2);
        assertThat(createResponse.path("steps")).hasSize(2);
        assertThat(createResponse.path("tags")).hasSize(2);
        assertThat(createResponse.path("tips").get(0).asText()).contains("焯水");

        JsonNode mine = perform(get("/api/recipes").param("mine", "true").param("size", "50")
                .header("Authorization", "Bearer " + tokenAlice), 200).path("data");
        assertThat(mine.path("total").asLong()).isEqualTo(1);
        assertThat(mine.path("items").get(0).path("id").asLong()).isEqualTo(recipeId);
        assertThat(mine.path("items").get(0).path("tags").toString()).contains("集成测试");

        JsonNode other = registerUser("other");
        String tokenOther = other.path("token").asText();
        perform(putJson("/api/recipes/" + recipeId, manualRecipeBody("越权修改"), tokenOther), 403);
        perform(delete("/api/recipes/" + recipeId).header("Authorization", "Bearer " + tokenOther), 403);

        Map<String, Object> updated = manualRecipeBody("测试红烧豆腐·改");
        updated.put("prepMinutes", 7);
        JsonNode updatedResponse = perform(putJson("/api/recipes/" + recipeId, updated, tokenAlice), 200)
                .path("data");
        assertThat(updatedResponse.path("title").asText()).isEqualTo("测试红烧豆腐·改");
        assertThat(updatedResponse.path("prepMinutes").asInt()).isEqualTo(7);
        assertThat(updatedResponse.path("steps")).hasSize(2);

        JsonNode detail = perform(get("/api/recipes/" + recipeId)
                .header("Authorization", "Bearer " + tokenAlice), 200).path("data");
        assertThat(detail.path("title").asText()).isEqualTo("测试红烧豆腐·改");
        assertThat(detail.path("favorited").asBoolean()).isFalse();
        assertThat(detail.path("viewCount").asInt()).isGreaterThanOrEqualTo(1);

        JsonNode favorite = perform(post("/api/recipes/" + recipeId + "/favorite")
                .header("Authorization", "Bearer " + tokenAlice), 200).path("data");
        assertThat(favorite.path("favorited").asBoolean()).isTrue();
        assertThat(favorite.path("favoriteCount").asInt()).isEqualTo(1);
        JsonNode favorites = perform(get("/api/recipes").param("favoriteOnly", "true").param("size", "50")
                .header("Authorization", "Bearer " + tokenAlice), 200).path("data");
        assertThat(favorites.path("total").asLong()).isEqualTo(1);
        assertThat(favorites.path("items").get(0).path("id").asLong()).isEqualTo(recipeId);

        JsonNode unfavorite = perform(post("/api/recipes/" + recipeId + "/favorite")
                .header("Authorization", "Bearer " + tokenAlice), 200).path("data");
        assertThat(unfavorite.path("favorited").asBoolean()).isFalse();
        assertThat(unfavorite.path("favoriteCount").asInt()).isZero();
        JsonNode noFavorites = perform(get("/api/recipes").param("favoriteOnly", "true").param("size", "50")
                .header("Authorization", "Bearer " + tokenAlice), 200).path("data");
        assertThat(noFavorites.path("total").asLong()).isZero();

        MvcResult export = mockMvc.perform(get("/api/recipes/" + recipeId + "/export")
                        .header("Authorization", "Bearer " + tokenAlice))
                .andExpect(status().isOk()).andReturn();
        assertThat(export.getResponse().getContentType()).contains("text/markdown");
        String markdown = export.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(markdown).contains("# 测试红烧豆腐·改").contains("## 食材").contains("## 步骤")
                .contains("北豆腐").contains("用时：19 分钟").contains("## 小贴士");

        JsonNode invalid = perform(postJson("/api/recipes", manualRecipeBody(" "), tokenAlice), 400);
        assertThat(invalid.path("message").asText()).contains("菜谱标题不能为空");

        perform(delete("/api/recipes/" + recipeId).header("Authorization", "Bearer " + tokenAlice), 200);
        perform(get("/api/recipes/" + recipeId).header("Authorization", "Bearer " + tokenAlice), 404);
        JsonNode afterDelete = perform(get("/api/recipes").param("mine", "true").param("size", "50")
                .header("Authorization", "Bearer " + tokenAlice), 200).path("data");
        assertThat(afterDelete.path("total").asLong()).isZero();
    }

    @Test
    void generationSucceedsWithMockProviderAndIsFullyRecorded() throws Exception {
        JsonNode user = registerUser("gen");
        String token = user.path("token").asText();
        long userId = user.path("user").path("id").asLong();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idea", "番茄牛腩");
        body.put("ingredients", List.of("番茄", "牛腩"));
        body.put("cuisine", "家常菜");
        body.put("taste", "酸甜");
        body.put("difficulty", "中等");
        body.put("servings", 3);
        body.put("maxCalories", 600);
        body.put("maxMinutes", 120);
        body.put("mealType", "晚餐");
        body.put("dietary", List.of());
        body.put("avoid", List.of());
        body.put("extra", "少油");

        JsonNode outcome = perform(postJson("/api/generations", body, token), 200).path("data");
        assertThat(outcome.path("status").asText()).isEqualTo("SUCCESS");
        assertThat(outcome.path("attempts").asInt()).isEqualTo(1);
        assertThat(outcome.path("provider").asText()).isEqualTo("mock");
        assertThat(outcome.path("model").asText()).isEqualTo("mock-chef-v1");
        assertThat(outcome.path("promptTokens").asInt()).isPositive();
        assertThat(outcome.path("completionTokens").asInt()).isPositive();

        JsonNode recipe = outcome.path("recipe");
        long recipeId = recipe.path("id").asLong();
        assertThat(outcome.path("recipeId").asLong()).isEqualTo(recipeId);
        assertThat(recipe.path("title").asText()).isEqualTo("番茄牛腩");
        assertThat(recipe.path("servings").asInt()).isEqualTo(3);
        assertThat(recipe.path("difficulty").asText()).isEqualTo("中等");
        assertThat(recipe.path("totalMinutes").asInt()).isEqualTo(90);
        assertThat(recipe.path("caloriesPerServing").asInt()).isEqualTo(420);
        assertThat(recipe.path("source").asText()).isEqualTo("AI");
        assertThat(recipe.path("aiModel").asText()).isEqualTo("mock-chef-v1");
        assertThat(recipe.path("ownerId").asLong()).isEqualTo(userId);
        assertThat(recipe.path("editable").asBoolean()).isTrue();
        assertThat(recipe.path("steps")).hasSize(4);

        JsonNode beef = null;
        for (JsonNode ingredient : recipe.path("ingredients")) {
            if ("牛腩".equals(ingredient.path("name").asText())) {
                beef = ingredient;
            }
        }
        assertThat(beef).isNotNull();
        assertThat(beef.path("amount").decimalValue()).isEqualByComparingTo(new BigDecimal("750"));

        JsonNode history = perform(get("/api/generations").param("page", "1").param("size", "10")
                .header("Authorization", "Bearer " + token), 200).path("data");
        assertThat(history.path("total").asLong()).isEqualTo(1);
        JsonNode record = history.path("items").get(0);
        assertThat(record.path("status").asText()).isEqualTo("SUCCESS");
        assertThat(record.path("attempts").asInt()).isEqualTo(1);
        assertThat(record.path("model").asText()).isEqualTo("mock-chef-v1");
        assertThat(record.path("provider").asText()).isEqualTo("mock");
        assertThat(record.path("request").path("idea").asText()).isEqualTo("番茄牛腩");
        assertThat(record.path("request").path("servings").asInt()).isEqualTo(3);
        assertThat(record.path("recipeId").asLong()).isEqualTo(recipeId);
        assertThat(record.path("recipeTitle").asText()).isEqualTo("番茄牛腩");
        assertThat(record.path("promptVersion").asInt()).isGreaterThanOrEqualTo(1);

        JsonNode stats = perform(get("/api/stats/overview")
                .header("Authorization", "Bearer " + token), 200).path("data");
        assertThat(stats.path("generationTotal").asLong()).isEqualTo(1);
        assertThat(stats.path("generationSuccess").asLong()).isEqualTo(1);
        assertThat(stats.path("generationFailed").asLong()).isZero();
        assertThat(stats.path("successRate").asDouble()).isEqualTo(100.0);
        assertThat(stats.path("myRecipeTotal").asLong()).isEqualTo(1);
        assertThat(stats.path("recipeTotal").asLong()).isGreaterThanOrEqualTo(21);
        assertThat(stats.path("generationTrend")).hasSize(7);
        assertThat(stats.path("generationTrend").get(6).path("total").asLong()).isEqualTo(1);
        boolean recentContainsGenerated = false;
        for (JsonNode item : stats.path("recentRecipes")) {
            if (item.path("id").asLong() == recipeId) {
                recentContainsGenerated = true;
            }
        }
        assertThat(recentContainsGenerated).isTrue();

        JsonNode detail = perform(get("/api/recipes/" + recipeId)
                .header("Authorization", "Bearer " + token), 200).path("data");
        assertThat(detail.path("title").asText()).isEqualTo("番茄牛腩");
        assertThat(detail.path("ingredients").get(0).path("name").asText()).isNotBlank();
    }

    @Test
    void generationAdaptsTheDishWhenVegetarianIsRequested() throws Exception {
        JsonNode user = registerUser("veg");
        String token = user.path("token").asText();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idea", "番茄牛腩");
        body.put("dietary", List.of("素食"));
        body.put("servings", 2);

        JsonNode outcome = perform(postJson("/api/generations", body, token), 200).path("data");
        assertThat(outcome.path("status").asText()).isEqualTo("SUCCESS");
        JsonNode recipe = outcome.path("recipe");
        assertThat(recipe.path("title").asText()).isEqualTo("番茄炒蛋");

        StringBuilder core = new StringBuilder();
        core.append(recipe.path("title").asText()).append('\n').append(recipe.path("summary").asText());
        for (JsonNode item : recipe.path("ingredients")) {
            core.append('\n').append(item.path("name").asText()).append(' ').append(item.path("note").asText(""));
            assertThat(item.path("name").asText()).doesNotContain("牛腩").doesNotContain("牛肉");
        }
        for (JsonNode step : recipe.path("steps")) {
            core.append('\n').append(step.path("action").asText());
        }
        assertThat(DietaryRules.isCompatible(core.toString(), List.of("素食"), List.of())).isTrue();
        assertThat(recipe.path("summary").asText()).contains("饮食限制");
    }

    @Test
    void generationFailureIsRetriedAndPersistedAsFailedRecord() throws Exception {
        JsonNode user = registerUser("fail");
        String token = user.path("token").asText();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idea", "想吃点东西");
        body.put("servings", 2);
        body.put("avoid", List.of("盐", "油", "蛋", "鸡", "肉", "鱼", "虾", "豆", "菜", "米", "面", "糖"));

        JsonNode outcome = perform(postJson("/api/generations", body, token), 200).path("data");
        assertThat(outcome.path("status").asText()).isEqualTo("FAILED");
        assertThat(outcome.path("attempts").asInt()).isEqualTo(2);
        assertThat(outcome.path("recordId").asLong()).isPositive();
        assertThat(outcome.path("errorMessage").asText()).contains("忌口食材");
        assertThat(outcome.path("recipe").isMissingNode() || outcome.path("recipe").isNull()).isTrue();
        assertThat(outcome.path("recipeId").isMissingNode() || outcome.path("recipeId").isNull()).isTrue();

        JsonNode history = perform(get("/api/generations").param("page", "1").param("size", "10")
                .header("Authorization", "Bearer " + token), 200).path("data");
        assertThat(history.path("total").asLong()).isEqualTo(1);
        JsonNode record = history.path("items").get(0);
        assertThat(record.path("status").asText()).isEqualTo("FAILED");
        assertThat(record.path("attempts").asInt()).isEqualTo(2);
        assertThat(record.path("errorMessage").asText()).isNotBlank();
        assertThat(record.path("promptTokens").asInt()).isPositive();

        JsonNode stats = perform(get("/api/stats/overview")
                .header("Authorization", "Bearer " + token), 200).path("data");
        assertThat(stats.path("generationTotal").asLong()).isEqualTo(1);
        assertThat(stats.path("generationSuccess").asLong()).isZero();
        assertThat(stats.path("generationFailed").asLong()).isEqualTo(1);
        assertThat(stats.path("successRate").asDouble()).isZero();
        assertThat(stats.path("myRecipeTotal").asLong()).isZero();
        assertThat(stats.path("favoriteTotal").asLong()).isZero();
    }

    @Test
    void adminCanUpdatePromptAndResetToDefault() throws Exception {
        String adminToken = login("admin", "admin123").path("token").asText();
        JsonNode prompt = perform(get("/api/admin/prompt").header("Authorization", "Bearer " + adminToken), 200)
                .path("data");
        int before = prompt.path("version").asInt();
        String originalName = prompt.path("name").asText();

        JsonNode user = registerUser("noaccess");
        perform(get("/api/admin/prompt").header("Authorization", "Bearer " + user.path("token").asText()), 403);

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("name", originalName + " · 测试");
        update.put("systemPrompt", prompt.path("systemPrompt").asText() + "\n\n补充：测试版本。");
        update.put("userPromptTemplate", prompt.path("userPromptTemplate").asText());
        update.put("temperature", 0.55);
        update.put("maxTokens", 2000);

        try {
            JsonNode updated = perform(put("/api/admin/prompt")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsBytes(update))
                    .header("Authorization", "Bearer " + adminToken), 200).path("data");
            assertThat(updated.path("version").asInt()).isEqualTo(before + 1);
            assertThat(updated.path("name").asText()).isEqualTo(originalName + " · 测试");
            assertThat(updated.path("systemPrompt").asText()).contains("补充：测试版本。");
            assertThat(updated.path("temperature").asDouble()).isEqualTo(0.55);
            assertThat(updated.path("maxTokens").asInt()).isEqualTo(2000);

            JsonNode reread = perform(get("/api/admin/prompt")
                    .header("Authorization", "Bearer " + adminToken), 200).path("data");
            assertThat(reread.path("version").asInt()).isEqualTo(before + 1);
            assertThat(reread.path("systemPrompt").asText()).contains("补充：测试版本。");

            JsonNode invalid = perform(put("/api/admin/prompt")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsBytes(Map.of("name", "只有名字")))
                    .header("Authorization", "Bearer " + adminToken), 400);
            assertThat(invalid.path("message").asText()).isNotBlank();
        } finally {
            JsonNode reset = perform(post("/api/admin/prompt/reset")
                    .header("Authorization", "Bearer " + adminToken), 200).path("data");
            assertThat(reset.path("version").asInt()).isEqualTo(before + 2);
            assertThat(reset.path("name").asText()).isEqualTo(PromptDefaults.NAME);
            assertThat(reset.path("systemPrompt").asText()).isEqualTo(PromptDefaults.SYSTEM_PROMPT);
            assertThat(reset.path("userPromptTemplate").asText()).isEqualTo(PromptDefaults.USER_PROMPT_TEMPLATE);
            assertThat(reset.path("temperature").decimalValue()).isEqualByComparingTo("0.70");
            assertThat(reset.path("maxTokens").asInt()).isEqualTo(2200);
        }
    }
}
