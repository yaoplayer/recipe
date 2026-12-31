package com.recipeai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.llm.DietaryRules;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NewFeaturesIntegrationTest {

    private static final AtomicInteger COUNTER = new AtomicInteger();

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

    private JsonNode registerUser() throws Exception {
        int n = COUNTER.incrementAndGet();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "feat" + n + Long.toString(System.nanoTime(), 36));
        body.put("password", "secret123");
        body.put("nickname", "新功能测试用户" + n);
        return perform(postJson("/api/auth/register", body, null), 200).path("data");
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    private String coreTextOf(JsonNode detail) {
        StringBuilder sb = new StringBuilder();
        sb.append(detail.path("title").asText()).append('\n').append(detail.path("summary").asText()).append('\n');
        for (JsonNode ingredient : detail.path("ingredients")) {
            sb.append(ingredient.path("name").asText()).append(' ')
                    .append(ingredient.path("note").asText("")).append(' ')
                    .append(ingredient.path("unit").asText("")).append('\n');
        }
        for (JsonNode step : detail.path("steps")) {
            sb.append(step.path("action").asText()).append('\n');
        }
        return sb.toString();
    }

    /* ------------------------------------------------------------------ */

    @Test
    void revisingARecipeCreatesALinkedCopyAndKeepsTheOriginal() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();
        long userId = user.path("user").path("id").asLong();

        JsonNode seedItems = perform(auth(get("/api/recipes").param("keyword", "番茄牛腩").param("size", "50"), token),
                200).path("data").path("items");
        long sourceId = -1;
        for (JsonNode item : seedItems) {
            if ("SEED".equals(item.path("source").asText())) {
                sourceId = item.path("id").asLong();
                break;
            }
        }
        assertThat(sourceId).isPositive();

        JsonNode original = perform(auth(get("/api/recipes/" + sourceId), token), 200).path("data");
        assertThat(original.path("title").asText()).isEqualTo("番茄牛腩");

        JsonNode outcome = perform(postJson("/api/recipes/" + sourceId + "/revise",
                Map.of("instruction", "做成素食版"), token), 200).path("data");
        assertThat(outcome.path("status").asText()).isEqualTo("SUCCESS");
        assertThat(outcome.path("attempts").asInt()).isEqualTo(1);
        assertThat(outcome.path("provider").asText()).isEqualTo("mock");
        assertThat(outcome.path("recipe").path("title").asText()).isEqualTo("番茄炒蛋");
        assertThat(outcome.path("recipe").path("source").asText()).isEqualTo("AI");
        assertThat(outcome.path("recipe").path("ownerId").asLong()).isEqualTo(userId);
        long newId = outcome.path("recipeId").asLong();
        assertThat(newId).isPositive().isNotEqualTo(sourceId);

        assertThat(DietaryRules.isCompatible(coreTextOf(outcome.path("recipe")), List.of("素食"), List.of()))
                .isTrue();

        JsonNode origin = perform(auth(get("/api/recipes/" + newId + "/origin"), token), 200).path("data");
        assertThat(origin.path("sourceRecipeId").asLong()).isEqualTo(sourceId);
        assertThat(origin.path("sourceTitle").asText()).isEqualTo("番茄牛腩");
        assertThat(origin.path("instruction").asText()).isEqualTo("做成素食版");

        JsonNode originalAfter = perform(auth(get("/api/recipes/" + sourceId), token), 200).path("data");
        assertThat(originalAfter.path("title").asText()).isEqualTo("番茄牛腩");
        assertThat(originalAfter.path("ownerId").asLong()).isNotEqualTo(userId);

        JsonNode second = perform(postJson("/api/recipes/" + sourceId + "/revise",
                Map.of("instruction", "份量改成 3 人份"), token), 200).path("data");
        assertThat(second.path("status").asText()).isEqualTo("SUCCESS");
        assertThat(second.path("recipe").path("title").asText()).isEqualTo("番茄牛腩");
        assertThat(second.path("recipe").path("servings").asInt()).isEqualTo(3);

        JsonNode mine = perform(auth(get("/api/recipes").param("mine", "true").param("size", "50"), token), 200)
                .path("data");
        assertThat(mine.path("total").asLong()).isEqualTo(2);
        List<Long> ids = new ArrayList<>();
        mine.path("items").forEach(item -> ids.add(item.path("id").asLong()));
        assertThat(ids).contains(newId, second.path("recipeId").asLong());

        Map<String, Object> blank = new LinkedHashMap<>();
        blank.put("instruction", "  ");
        JsonNode invalid = perform(postJson("/api/recipes/" + sourceId + "/revise", blank, token), 400);
        assertThat(invalid.path("message").asText()).contains("想怎么改");
    }

    @Test
    void deletingRecipesClearsRevisionReferencesInBothDirections() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "溯源测试菜");
        body.put("summary", "用来验证删除菜谱后改写记录不会留下悬挂引用。");
        body.put("cuisine", "家常菜");
        body.put("difficulty", "简单");
        body.put("prepMinutes", 5);
        body.put("cookMinutes", 10);
        body.put("servings", 2);
        body.put("caloriesPerServing", 260);
        body.put("ingredients", List.of(
                Map.of("name", "北豆腐", "amount", 400, "unit", "g", "note", "切块"),
                Map.of("name", "生抽", "amount", 10, "unit", "ml", "note", "")));
        body.put("steps", List.of(
                Map.of("action", "北豆腐切块焯水。", "durationMinutes", 3),
                Map.of("action", "加生抽小火烧至入味。", "durationMinutes", 7)));
        long sourceId = perform(postJson("/api/recipes", body, token), 200)
                .path("data").path("id").asLong();

        // 1) 删除改写产物：改写记录保留，但 new_recipe_id 应被置空，来源查询不再命中
        JsonNode firstCopy = perform(postJson("/api/recipes/" + sourceId + "/revise",
                Map.of("instruction", "做成素食版"), token), 200).path("data");
        assertThat(firstCopy.path("status").asText()).isEqualTo("SUCCESS");
        long copyId = firstCopy.path("recipeId").asLong();
        JsonNode beforeDelete = perform(auth(get("/api/recipes/" + copyId + "/origin"), token), 200).path("data");
        assertThat(beforeDelete.path("sourceRecipeId").asLong()).isEqualTo(sourceId);

        perform(auth(delete("/api/recipes/" + copyId), token), 200);
        JsonNode originAfterCopyDelete = perform(auth(get("/api/recipes/" + copyId + "/origin"), token), 200);
        assertThat(originAfterCopyDelete.path("data").isMissingNode()
                || originAfterCopyDelete.path("data").isNull()).isTrue();

        // 2) 再改写一份后删除源菜谱：以它作为 source_recipe_id 的改写记录应被清除，副本回到无来源状态
        JsonNode secondCopy = perform(postJson("/api/recipes/" + sourceId + "/revise",
                Map.of("instruction", "份量改成 3 人份"), token), 200).path("data");
        assertThat(secondCopy.path("status").asText()).isEqualTo("SUCCESS");
        long secondCopyId = secondCopy.path("recipeId").asLong();
        assertThat(secondCopy.path("recipe").path("servings").asInt()).isEqualTo(3);

        perform(auth(delete("/api/recipes/" + sourceId), token), 200);
        JsonNode originAfterSourceDelete = perform(auth(get("/api/recipes/" + secondCopyId + "/origin"), token), 200);
        assertThat(originAfterSourceDelete.path("data").isMissingNode()
                || originAfterSourceDelete.path("data").isNull()).isTrue();

        // 3) 副本自身仍可正常删除
        perform(auth(delete("/api/recipes/" + secondCopyId), token), 200);
    }

    @Test
    void weeklyPlanIsGeneratedFilteredAndShoppingListCanBeChecked() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", "测试的三日素餐");
        request.put("startDate", "2026-12-28");
        request.put("days", 3);
        request.put("servings", 2);
        request.put("targetCalories", 1800);
        request.put("cuisine", null);
        request.put("dietary", List.of("素食"));
        request.put("avoid", List.of("花生"));

        JsonNode plan = perform(postJson("/api/meal-plans", request, token), 200).path("data");
        long planId = plan.path("id").asLong();
        assertThat(planId).isPositive();
        assertThat(plan.path("name").asText()).isEqualTo("测试的三日素餐");
        assertThat(plan.path("days").asInt()).isEqualTo(3);
        assertThat(plan.path("servings").asInt()).isEqualTo(2);
        assertThat(plan.path("targetCalories").asInt()).isEqualTo(1800);
        assertThat(plan.path("dietary").toString()).contains("素食");
        assertThat(plan.path("avoid").toString()).contains("花生");
        assertThat(plan.path("totalMeals").asInt()).isEqualTo(9);
        assertThat(plan.path("planDays")).hasSize(3);
        assertThat(plan.path("startDate").asText()).isEqualTo("2026-12-28");
        assertThat(plan.path("endDate").asText()).isEqualTo("2026-12-30");

        Set<Long> distinctRecipes = new HashSet<>();
        for (int dayIndex = 0; dayIndex < 3; dayIndex++) {
            JsonNode day = plan.path("planDays").get(dayIndex);
            assertThat(day.path("dayNo").asInt()).isEqualTo(dayIndex + 1);
            assertThat(day.path("date").asText()).isEqualTo("2026-12-" + (28 + dayIndex));
            assertThat(day.path("meals")).hasSize(3);
            int sumCalories = 0;
            int expectedMealType = 0;
            for (JsonNode meal : day.path("meals")) {
                assertThat(meal.path("mealType").asText()).isIn("早餐", "午餐", "晚餐");
                assertThat(meal.path("mealType").asText())
                        .isEqualTo(List.of("早餐", "午餐", "晚餐").get(expectedMealType++));
                long recipeId = meal.path("recipeId").asLong();
                distinctRecipes.add(recipeId);
                sumCalories += meal.path("caloriesPerServing").asInt(0);
                assertThat(meal.path("recipeTitle").asText()).isNotBlank();
                JsonNode detail = perform(auth(get("/api/recipes/" + recipeId), token), 200).path("data");
                assertThat(DietaryRules.isCompatible(coreTextOf(detail), List.of("素食"), List.of("花生")))
                        .as("meal %s should satisfy the plan's filters", meal.path("recipeTitle").asText())
                        .isTrue();
            }
            assertThat(day.path("totalCalories").asInt()).isEqualTo(sumCalories);
        }
        assertThat(distinctRecipes.size()).isGreaterThanOrEqualTo(4);

        JsonNode plans = perform(auth(get("/api/meal-plans"), token), 200).path("data");
        assertThat(plans.isArray()).isTrue();
        boolean found = false;
        for (JsonNode item : plans) {
            if (item.path("id").asLong() == planId) {
                found = true;
            }
        }
        assertThat(found).isTrue();

        JsonNode shopping = perform(auth(get("/api/meal-plans/" + planId + "/shopping-list"), token), 200)
                .path("data");
        assertThat(shopping.path("totalItems").asInt()).isPositive();
        assertThat(shopping.path("checkedItems").asInt()).isZero();
        assertThat(shopping.path("categories").size()).isPositive();
        assertThat(shopping.path("categories").toString()).contains("蔬菜水果").contains("调味料");
        JsonNode firstItem = null;
        for (JsonNode category : shopping.path("categories")) {
            for (JsonNode item : category.path("items")) {
                if (firstItem == null && !item.path("key").asText().isBlank()) {
                    firstItem = item;
                }
            }
        }
        assertThat(firstItem).isNotNull();
        String key = firstItem.path("key").asText();
        assertThat(firstItem.path("recipes").size()).isGreaterThanOrEqualTo(1);

        JsonNode checked = perform(postJson("/api/meal-plans/" + planId + "/shopping-list/check",
                Map.of("key", key, "checked", true), token), 200);
        assertThat(checked.path("code").asInt()).isEqualTo(200);
        JsonNode shoppingAfter = perform(auth(get("/api/meal-plans/" + planId + "/shopping-list"), token), 200)
                .path("data");
        assertThat(shoppingAfter.path("checkedItems").asInt()).isEqualTo(1);
        boolean itemChecked = false;
        for (JsonNode category : shoppingAfter.path("categories")) {
            for (JsonNode item : category.path("items")) {
                if (key.equals(item.path("key").asText())) {
                    itemChecked = item.path("checked").asBoolean();
                }
            }
        }
        assertThat(itemChecked).isTrue();

        JsonNode other = registerUser();
        String otherToken = other.path("token").asText();
        perform(auth(get("/api/meal-plans/" + planId), otherToken), 403);
        perform(auth(get("/api/meal-plans/" + planId + "/shopping-list"), otherToken), 403);
        perform(auth(delete("/api/meal-plans/" + planId), otherToken), 403);

        perform(auth(delete("/api/meal-plans/" + planId), token), 200);
        perform(auth(get("/api/meal-plans/" + planId), token), 404);
        JsonNode plansAfterDelete = perform(auth(get("/api/meal-plans"), token), 200).path("data");
        assertThat(plansAfterDelete.size()).isZero();
    }

    @Test
    void pantryMatchUsesAliasesAndRanksByMainIngredientCoverage() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ingredients", List.of("西红柿", "蛋", "马铃薯"));
        body.put("dietary", List.of());
        body.put("avoid", List.of());
        body.put("limit", 9);
        JsonNode response = perform(postJson("/api/recommendations/by-ingredients", body, token), 200)
                .path("data");
        assertThat(response.path("scannedRecipes").asInt()).isGreaterThanOrEqualTo(21);
        assertThat(response.path("matches").size()).isPositive();
        JsonNode first = response.path("matches").get(0);
        assertThat(first.path("title").asText()).contains("番茄");
        assertThat(first.path("matchPercent").asInt()).isGreaterThanOrEqualTo(60);
        assertThat(first.path("matchedIngredients").toString()).contains("番茄").contains("鸡蛋");
        assertThat(first.path("missingIngredients").toString()).contains("小葱");
        assertThat(first.path("totalMainIngredients").asInt())
                .isEqualTo(first.path("matchedCount").asInt() + first.path("missingIngredients").size());

        Map<String, Object> filtered = new LinkedHashMap<>();
        filtered.put("ingredients", List.of("番茄", "鸡蛋", "土豆"));
        filtered.put("dietary", List.of("素食"));
        filtered.put("avoid", List.of("鸡蛋"));
        filtered.put("limit", 12);
        JsonNode filteredResponse = perform(postJson("/api/recommendations/by-ingredients", filtered, token), 200)
                .path("data");
        assertThat(filteredResponse.path("matches").size()).isPositive();
        for (JsonNode match : filteredResponse.path("matches")) {
            JsonNode detail = perform(auth(get("/api/recipes/" + match.path("recipeId").asLong()), token), 200)
                    .path("data");
            String text = coreTextOf(detail);
            assertThat(DietaryRules.isCompatible(text, List.of("素食"), List.of("鸡蛋")))
                    .as("recommendation %s must respect filters", match.path("title").asText()).isTrue();
            assertThat(match.path("title").asText()).doesNotContain("牛腩");
        }

        Map<String, Object> invalid = new LinkedHashMap<>();
        invalid.put("ingredients", List.of());
        JsonNode bad = perform(postJson("/api/recommendations/by-ingredients", invalid, token), 400);
        assertThat(bad.path("message").asText()).contains("请至少添加");
    }
}
