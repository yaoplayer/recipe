package com.recipeai.llm;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class MockRecipeLibraryTest {

    @Test
    void offersAnExpandedLibraryAcrossSixteenCuisines() {
        var blueprints = MockRecipeLibrary.blueprints();

        assertThat(blueprints).hasSize(39);
        assertThat(blueprints.stream().map(item -> item.recipe().title()).distinct().count()).isEqualTo(39);
        Set<String> cuisines = blueprints.stream()
                .map(item -> item.recipe().cuisine())
                .collect(Collectors.toSet());
        assertThat(cuisines).hasSize(16);
        assertThat(cuisines).contains(
                "家常菜", "川菜", "粤菜", "湘菜", "鲁菜", "苏菜", "浙菜", "闽菜", "徽菜",
                "东北菜", "西北菜", "云南菜", "日韩料理", "东南亚菜", "西餐", "轻食");

        assertThat(blueprints.stream().filter(item -> "湘菜".equals(item.recipe().cuisine()))
                .map(item -> item.recipe().title()))
                .containsExactlyInAnyOrder("农家小炒肉", "剁椒鱼头");
        assertThat(blueprints.stream().filter(item -> "西北菜".equals(item.recipe().cuisine()))
                .map(item -> item.recipe().title()))
                .containsExactlyInAnyOrder("新疆大盘鸡", "西红柿疙瘩汤");
        assertThat(blueprints.stream().filter(item -> "日韩料理".equals(item.recipe().cuisine()))
                .map(item -> item.recipe().title()))
                .containsExactlyInAnyOrder("日式照烧鸡腿饭", "韩式泡菜豆腐汤");
        assertThat(blueprints.stream().filter(item -> "东南亚菜".equals(item.recipe().cuisine()))
                .map(item -> item.recipe().title()))
                .containsExactly("泰式冬阴功汤");
    }

    @Test
    void everyExpandedRecipeHasTasteTagsIngredientsAndSteps() {
        for (MockRecipeLibrary.Blueprint blueprint : MockRecipeLibrary.blueprints()) {
            var recipe = blueprint.recipe();
            assertThat(recipe.cuisine()).as("cuisine of %s", recipe.title()).isNotBlank();
            assertThat(recipe.tags()).as("tags of %s", recipe.title()).isNotEmpty();
            assertThat(recipe.ingredients()).as("ingredients of %s", recipe.title()).hasSizeGreaterThanOrEqualTo(2);
            assertThat(recipe.steps()).as("steps of %s", recipe.title()).hasSizeGreaterThanOrEqualTo(2);
            assertThat(recipe.nutrition().caloriesPerServing()).as("calories of %s", recipe.title()).isPositive();
            assertThat(blueprint.keywords()).as("keywords of %s", recipe.title()).isNotEmpty();
        }
    }
}
