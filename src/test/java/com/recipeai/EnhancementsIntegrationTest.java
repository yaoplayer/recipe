package com.recipeai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 覆盖本轮增强功能：营养交叉核算、改写版本链、饮食偏好档案、餐单换一道与每日宏量汇总、
 * 购物清单常备调料标记、相似菜谱推荐。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EnhancementsIntegrationTest {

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

    private MockHttpServletRequestBuilder putJson(String url, Object body, String token) throws Exception {
        return put(url).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(body))
                .header("Authorization", "Bearer " + token);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    private JsonNode registerUser() throws Exception {
        int n = COUNTER.incrementAndGet();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "enh" + n + Long.toString(System.nanoTime(), 36));
        body.put("password", "secret123");
        body.put("nickname", "增强功能用户" + n);
        return perform(postJson("/api/auth/register", body, null), 200).path("data");
    }

    private Map<String, Object> recipeBody(String title, int calories) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("summary", "验证增强功能用的测试菜谱。");
        body.put("cuisine", "家常菜");
        body.put("difficulty", "简单");
        body.put("prepMinutes", 3);
        body.put("cookMinutes", 5);
        body.put("servings", 1);
        body.put("caloriesPerServing", calories);
        body.put("proteinPerServing", 15.0);
        body.put("fatPerServing", 10.0);
        body.put("carbsPerServing", 2.0);
        body.put("tags", List.of("测试"));
        body.put("tips", List.of("测试用。"));
        body.put("ingredients", List.of(
                Map.of("name", "北豆腐", "amount", 200, "unit", "g", "note", ""),
                Map.of("name", "食用油", "amount", 10, "unit", "ml", "note", ""),
                Map.of("name", "盐", "amount", 2, "unit", "g", "note", "")));
        body.put("steps", List.of(
                Map.of("action", "北豆腐切块，撒盐腌一下。", "durationMinutes", 2),
                Map.of("action", "热锅下油，把豆腐煎至两面金黄。", "durationMinutes", 5)));
        return body;
    }

    private long createRecipe(String token, String title, int calories) throws Exception {
        return perform(postJson("/api/recipes", recipeBody(title, calories), token), 200)
                .path("data").path("id").asLong();
    }

    /* ------------------------------------------------------------------ */

    @Test
    void nutritionAuditFlagsConsistentAndDeviatingCalories() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();

        // 北豆腐 200g(≈196 kcal)+食用油 10ml(≈90 kcal) ≈ 286 kcal；标注 285 kcal 应判定一致
        JsonNode consistent = perform(postJson("/api/recipes", recipeBody("营养核对·一致", 285), token), 200)
                .path("data").path("nutritionAudit");
        assertThat(consistent.path("status").asText()).isEqualTo("CONSISTENT");
        assertThat(consistent.path("estimatedCalories").asInt()).isBetween(278, 294);
        assertThat(consistent.path("coveragePercent").asInt()).isEqualTo(100);
        assertThat(consistent.path("message").asText()).contains("独立核算");

        // 同一配方标注 900 kcal 应判定偏差较大
        JsonNode deviating = perform(postJson("/api/recipes", recipeBody("营养核对·偏差", 900), token), 200)
                .path("data").path("nutritionAudit");
        assertThat(deviating.path("status").asText()).isEqualTo("DEVIATION");
        assertThat(deviating.path("deviationPercent").asInt()).isGreaterThan(100);

        // 示例菜谱也应带有核算结果
        JsonNode seed = perform(auth(get("/api/recipes").param("keyword", "番茄牛腩").param("size", "50"), token), 200)
                .path("data").path("items");
        long seedId = -1;
        for (JsonNode item : seed) {
            if ("SEED".equals(item.path("source").asText())) {
                seedId = item.path("id").asLong();
                break;
            }
        }
        assertThat(seedId).isPositive();
        JsonNode seedDetail = perform(auth(get("/api/recipes/" + seedId), token), 200).path("data");
        assertThat(seedDetail.path("nutritionAudit").path("status").asText())
                .isIn("CONSISTENT", "DEVIATION", "UNVERIFIED");
        assertThat(seedDetail.path("nutritionAudit").path("message").asText()).isNotBlank();
    }

    @Test
    void versionChainLinksOriginalAndRevisionDescendants() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();
        long sourceId = createRecipe(token, "版本链测试菜", 260);

        JsonNode first = perform(postJson("/api/recipes/" + sourceId + "/revise",
                Map.of("instruction", "做成素食版"), token), 200).path("data");
        assertThat(first.path("status").asText()).isEqualTo("SUCCESS");
        long copyOne = first.path("recipeId").asLong();

        JsonNode second = perform(postJson("/api/recipes/" + copyOne + "/revise",
                Map.of("instruction", "份量改成 3 人份"), token), 200).path("data");
        assertThat(second.path("status").asText()).isEqualTo("SUCCESS");
        long copyTwo = second.path("recipeId").asLong();

        JsonNode versions = perform(auth(get("/api/recipes/" + copyTwo + "/versions"), token), 200).path("data");
        assertThat(versions.path("rootId").asLong()).isEqualTo(sourceId);
        assertThat(versions.path("currentId").asLong()).isEqualTo(copyTwo);
        assertThat(versions.path("versions")).hasSize(3);
        assertThat(versions.path("versions").get(0).path("recipeId").asLong()).isEqualTo(sourceId);
        assertThat(versions.path("versions").get(0).path("current").asBoolean()).isFalse();
        assertThat(versions.path("versions").get(1).path("recipeId").asLong()).isEqualTo(copyOne);
        assertThat(versions.path("versions").get(1).path("instruction").asText()).isEqualTo("做成素食版");
        assertThat(versions.path("versions").get(2).path("recipeId").asLong()).isEqualTo(copyTwo);
        assertThat(versions.path("versions").get(2).path("current").asBoolean()).isTrue();

        // 从中间版本也能看到整条链
        JsonNode middle = perform(auth(get("/api/recipes/" + copyOne + "/versions"), token), 200).path("data");
        assertThat(middle.path("versions")).hasSize(3);
        assertThat(middle.path("versions").get(1).path("current").asBoolean()).isTrue();
    }

    @Test
    void preferenceProfileIsSavedLoadedAndUpdated() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();

        JsonNode empty = perform(auth(get("/api/preferences"), token), 200);
        assertThat(empty.path("data").isMissingNode() || empty.path("data").isNull()).isTrue();

        Map<String, Object> pref = new LinkedHashMap<>();
        pref.put("cuisine", "川菜");
        pref.put("taste", "香辣");
        pref.put("difficulty", "简单");
        pref.put("mealType", "晚餐");
        pref.put("servings", 3);
        pref.put("maxCalories", 700);
        pref.put("maxMinutes", 45);
        pref.put("dietary", List.of("素食"));
        pref.put("avoid", List.of("花生", "香菜"));
        pref.put("extra", "少油少盐");
        JsonNode saved = perform(putJson("/api/preferences", pref, token), 200).path("data");
        assertThat(saved.path("cuisine").asText()).isEqualTo("川菜");
        assertThat(saved.path("servings").asInt()).isEqualTo(3);
        assertThat(saved.path("maxCalories").asInt()).isEqualTo(700);
        assertThat(saved.path("dietary").toString()).contains("素食");
        assertThat(saved.path("avoid").toString()).contains("花生").contains("香菜");
        assertThat(saved.path("updatedAt").asText()).isNotBlank();

        JsonNode loaded = perform(auth(get("/api/preferences"), token), 200).path("data");
        assertThat(loaded.path("taste").asText()).isEqualTo("香辣");
        assertThat(loaded.path("maxMinutes").asInt()).isEqualTo(45);

        pref.put("servings", 4);
        pref.put("cuisine", null);
        JsonNode updated = perform(putJson("/api/preferences", pref, token), 200).path("data");
        assertThat(updated.path("servings").asInt()).isEqualTo(4);
        assertThat(updated.path("cuisine").isMissingNode() || updated.path("cuisine").isNull()).isTrue();

        // 未登录不可读取偏好
        perform(get("/api/preferences"), 401);
    }

    @Test
    void mealPlanCanSwapSingleMealAndExposeMacrosAndStaples() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", "换菜测试餐单");
        request.put("startDate", "2026-12-28");
        request.put("days", 3);
        request.put("servings", 2);
        request.put("targetCalories", 1800);
        request.put("dietary", List.of());
        request.put("avoid", List.of());
        JsonNode plan = perform(postJson("/api/meal-plans", request, token), 200).path("data");
        long planId = plan.path("id").asLong();

        JsonNode dayOne = plan.path("planDays").get(0);
        assertThat(dayOne.path("totalProtein").isNumber()).isTrue();
        assertThat(dayOne.path("totalFat").isNumber()).isTrue();
        assertThat(dayOne.path("totalCarbs").isNumber()).isTrue();
        assertThat(dayOne.path("meals")).hasSize(3);
        long originalRecipeId = dayOne.path("meals").get(0).path("recipeId").asLong();
        String mealType = dayOne.path("meals").get(0).path("mealType").asText();

        JsonNode replaced = perform(postJson("/api/meal-plans/" + planId + "/replace-meal",
                Map.of("dayNo", 1, "mealType", mealType), token), 200).path("data");
        JsonNode newDayOne = replaced.path("planDays").get(0);
        assertThat(newDayOne.path("meals")).hasSize(3);
        long newRecipeId = newDayOne.path("meals").get(0).path("recipeId").asLong();
        assertThat(newRecipeId).isNotEqualTo(originalRecipeId);
        assertThat(newDayOne.path("meals").get(0).path("mealType").asText()).isEqualTo(mealType);

        Set<Long> dayIds = new HashSet<>();
        for (JsonNode meal : newDayOne.path("meals")) {
            dayIds.add(meal.path("recipeId").asLong());
        }
        assertThat(dayIds).hasSize(3);

        // 别人的餐单不能替换
        JsonNode other = registerUser();
        perform(postJson("/api/meal-plans/" + planId + "/replace-meal",
                Map.of("dayNo", 1, "mealType", mealType), other.path("token").asText()), 403);

        // 购物清单：每项带常备调料标记，且真实数据中同时存在常备与需采购两类
        JsonNode shopping = perform(auth(get("/api/meal-plans/" + planId + "/shopping-list"), token), 200)
                .path("data");
        boolean sawBooleanField = true;
        boolean hasStaple = false;
        boolean hasToBuy = false;
        for (JsonNode category : shopping.path("categories")) {
            for (JsonNode item : category.path("items")) {
                if (!item.path("staple").isBoolean()) {
                    sawBooleanField = false;
                } else if (item.path("staple").asBoolean()) {
                    hasStaple = true;
                } else {
                    hasToBuy = true;
                }
            }
        }
        assertThat(sawBooleanField).isTrue();
        assertThat(hasStaple).isTrue();
        assertThat(hasToBuy).isTrue();
    }

    @Test
    void similarRecipesAreScoredBySharedIngredientsAndTags() throws Exception {
        JsonNode user = registerUser();
        String token = user.path("token").asText();

        JsonNode seeds = perform(auth(get("/api/recipes").param("keyword", "番茄牛腩").param("size", "50"), token), 200)
                .path("data").path("items");
        long seedId = -1;
        for (JsonNode item : seeds) {
            if ("SEED".equals(item.path("source").asText()) && "番茄牛腩".equals(item.path("title").asText())) {
                seedId = item.path("id").asLong();
                break;
            }
        }
        assertThat(seedId).isPositive();

        JsonNode similar = perform(auth(get("/api/recipes/" + seedId + "/similar").param("limit", "4"), token), 200)
                .path("data");
        assertThat(similar.isArray()).isTrue();
        assertThat(similar.size()).isBetween(1, 4);
        boolean sharedFound = false;
        for (JsonNode item : similar) {
            assertThat(item.path("id").asLong()).isNotEqualTo(seedId);
            assertThat(item.path("title").asText()).isNotBlank();
            assertThat(item.path("totalMinutes").asInt()).isGreaterThan(0);
            if (item.path("sharedIngredients").size() > 0) {
                sharedFound = true;
            }
        }
        assertThat(sharedFound).isTrue();
    }
}
