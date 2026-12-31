package com.recipeai.llm;

import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GenerationRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MockRecipeComposerTest {

    private final MockRecipeComposer composer = new MockRecipeComposer();
    private final RecipeNormalizer normalizer = new RecipeNormalizer();
    private final RecipeValidator validator = new RecipeValidator();

    private GenerationRequest request(String idea, List<String> ingredients, String cuisine, String taste,
                                      String difficulty, Integer servings, Integer maxCalories, Integer maxMinutes,
                                      String mealType, List<String> dietary, List<String> avoid, String extra) {
        return new GenerationRequest(idea, ingredients, cuisine, taste, difficulty, servings,
                maxCalories, maxMinutes, mealType, dietary, avoid, extra, "zh");
    }

    private GeneratedIngredient ingredientNamed(GeneratedRecipe recipe, String name) {
        return recipe.ingredients().stream()
                .filter(item -> name.equals(item.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("未找到食材：" + name));
    }

    @Test
    void matchesTheIdeaAndScalesAmountsToRequestedServings() {
        GenerationRequest request = request("番茄牛腩", List.of("番茄", "牛腩"), "家常菜", "酸甜",
                "中等", 3, 600, 120, "晚餐", List.of(), List.of(), "少油");

        GeneratedRecipe recipe = normalizer.normalize(composer.compose(request));

        assertThat(recipe.title()).isEqualTo("番茄牛腩");
        assertThat(recipe.servings()).isEqualTo(3);
        assertThat(recipe.difficulty()).isEqualTo("中等");
        assertThat(ingredientNamed(recipe, "牛腩").amount()).isEqualByComparingTo(new BigDecimal("750"));
        assertThat(recipe.nutrition().caloriesPerServing()).isEqualTo(420);
        assertThat(validator.validate(recipe, request)).isEmpty();
        assertThat(recipe.summary()).doesNotContain("已按你的饮食限制与忌口调整");
    }

    @Test
    void refusesMeatForVegetarianRequestsAndRespectsAvoidLists() {
        GenerationRequest vegetarian = request("宫保鸡丁", List.of(), null, null, null, 2,
                null, null, null, List.of("素食"), List.of("花生", "辣椒"), null);
        GeneratedRecipe adapted = normalizer.normalize(composer.compose(vegetarian));

        assertThat(adapted.title()).isNotEqualTo("宫保鸡丁");
        assertThat(adapted.summary()).contains("已按你的饮食限制与忌口调整");
        assertThat(DietaryRules.isCompatible(RecipeValidator.coreText(adapted), vegetarian.dietary(),
                vegetarian.avoid())).isTrue();
        assertThat(validator.validate(adapted, vegetarian)).isEmpty();

        GenerationRequest avoidTomato = request("番茄牛腩", List.of(), null, null, null, 2,
                null, null, null, List.of(), List.of("番茄"), null);
        GeneratedRecipe withoutTomato = normalizer.normalize(composer.compose(avoidTomato));
        assertThat(withoutTomato.title()).doesNotContain("番茄").isNotEqualTo("番茄牛腩");
        assertThat(withoutTomato.ingredients()).noneMatch(item -> item.name().contains("番茄"));
        assertThat(validator.validate(withoutTomato, avoidTomato)).isEmpty();
    }

    @Test
    void respectsCalorieAndTotalTimeLimits() {
        GenerationRequest request = request("红烧肉", List.of(), null, null, null, 2,
                150, 15, null, List.of(), List.of(), null);

        GeneratedRecipe recipe = normalizer.normalize(composer.compose(request));

        assertThat(recipe.nutrition().caloriesPerServing()).isLessThanOrEqualTo(150);
        assertThat(recipe.prepMinutes() + recipe.cookMinutes()).isLessThanOrEqualTo(15);
        assertThat(recipe.title()).isNotEqualTo("红烧肉");
        assertThat(validator.validate(recipe, request)).isEmpty();
    }

    @Test
    void composesASafeFallbackWhenNoBlueprintFitsAllConstraints() {
        GenerationRequest request = request("彩虹能量碗", List.of("藜麦", "牛油果"), null, null, null, 1,
                200, 10, null, List.of("纯素"), List.of("黄瓜"), null);

        GeneratedRecipe recipe = normalizer.normalize(composer.compose(request));

        assertThat(recipe.title()).isEqualTo("家常烧豆腐");
        assertThat(recipe.servings()).isEqualTo(1);
        assertThat(recipe.nutrition().caloriesPerServing()).isLessThanOrEqualTo(200);
        assertThat(recipe.prepMinutes() + recipe.cookMinutes()).isLessThanOrEqualTo(10);
        assertThat(recipe.ingredients()).anyMatch(item -> item.name().equals("北豆腐"));
        assertThat(DietaryRules.isCompatible(RecipeValidator.coreText(recipe), request.dietary(),
                request.avoid())).isTrue();
        assertThat(validator.validate(recipe, request)).isEmpty();
    }

    @Test
    void describesRequestedDifficultyWithoutChangingTheChosenDish() {
        GenerationRequest request = request("番茄炒蛋", List.of(), null, null, "进阶", 2,
                null, null, null, List.of(), List.of(), null);

        GeneratedRecipe recipe = normalizer.normalize(composer.compose(request));

        assertThat(recipe.title()).isEqualTo("番茄炒蛋");
        assertThat(recipe.difficulty()).isEqualTo("进阶");
        assertThat(validator.validate(recipe, request)).isEmpty();
    }
}
