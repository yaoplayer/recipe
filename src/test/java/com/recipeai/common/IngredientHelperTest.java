package com.recipeai.common;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IngredientHelperTest {

    @Test
    void aliasesLetCommonIngredientNamesMatch() {
        assertThat(IngredientMatcher.matches("西红柿", "番茄")).isTrue();
        assertThat(IngredientMatcher.matches("马铃薯", "土豆")).isTrue();
        assertThat(IngredientMatcher.matches("牛肉", "牛腩")).isTrue();
        assertThat(IngredientMatcher.matches("蛋", "鸡蛋")).isTrue();
        assertThat(IngredientMatcher.matches("虾", "基围虾")).isTrue();
        assertThat(IngredientMatcher.matches("蒜", "大蒜")).isTrue();
        assertThat(IngredientMatcher.matches("葱", "小葱")).isTrue();
        assertThat(IngredientMatcher.matches("香菇", "鲜香菇")).isTrue();
        assertThat(IngredientMatcher.matches("酱油", "生抽")).isTrue();
        assertThat(IngredientMatcher.matches("花生", "熟花生米")).isTrue();

        assertThat(IngredientMatcher.matches("番茄", "牛腩")).isFalse();
        assertThat(IngredientMatcher.coveredByAny("番茄", List.of("西红柿", "鸡蛋"))).isTrue();
        assertThat(IngredientMatcher.coveredByAny("牛腩", List.of("西红柿", "鸡蛋"))).isFalse();
    }

    @Test
    void categorizesIngredientsForTheShoppingList() {
        assertThat(IngredientCategory.categoryOf("番茄")).isEqualTo(IngredientCategory.VEGETABLE);
        assertThat(IngredientCategory.categoryOf("西兰花")).isEqualTo(IngredientCategory.VEGETABLE);
        assertThat(IngredientCategory.categoryOf("牛腩")).isEqualTo(IngredientCategory.MEAT_EGG);
        assertThat(IngredientCategory.categoryOf("鸡蛋")).isEqualTo(IngredientCategory.MEAT_EGG);
        assertThat(IngredientCategory.categoryOf("虾仁")).isEqualTo(IngredientCategory.SEAFOOD);
        assertThat(IngredientCategory.categoryOf("牛奶")).isEqualTo(IngredientCategory.DAIRY);
        assertThat(IngredientCategory.categoryOf("米饭")).isEqualTo(IngredientCategory.STAPLE);
        assertThat(IngredientCategory.categoryOf("木耳")).isEqualTo(IngredientCategory.DRIED);
        assertThat(IngredientCategory.categoryOf("生抽")).isEqualTo(IngredientCategory.SEASONING);
        assertThat(IngredientCategory.categoryOf("牛油果")).isEqualTo(IngredientCategory.VEGETABLE);
        assertThat(IngredientCategory.categoryOf("海蛎")).isEqualTo(IngredientCategory.SEAFOOD);
        assertThat(IngredientCategory.categoryOf("笋干")).isEqualTo(IngredientCategory.DRIED);
        assertThat(IngredientCategory.categoryOf("面粉")).isEqualTo(IngredientCategory.STAPLE);
        assertThat(IngredientCategory.categoryOf("草菇")).isEqualTo(IngredientCategory.VEGETABLE);
        assertThat(IngredientCategory.categoryOf("荸荠")).isEqualTo(IngredientCategory.VEGETABLE);
        assertThat(IngredientCategory.categoryOf("鱼露")).isEqualTo(IngredientCategory.SEASONING);
        assertThat(IngredientCategory.categoryOf("清水")).isEqualTo(IngredientCategory.OTHER);
    }

    @Test
    void pantryItemsAndUnitsAreNormalized() {
        assertThat(IngredientCategory.isPantry("盐")).isTrue();
        assertThat(IngredientCategory.isPantry("食用油")).isTrue();
        assertThat(IngredientCategory.isPantry("生抽")).isTrue();
        assertThat(IngredientCategory.isPantry("清水")).isTrue();
        assertThat(IngredientCategory.isPantry("番茄")).isFalse();
        assertThat(IngredientCategory.isPantry("鸡胸肉")).isFalse();
        assertThat(IngredientCategory.isPantry("牛油果")).isFalse();

        assertThat(IngredientCategory.normalizeUnit("克")).isEqualTo("g");
        assertThat(IngredientCategory.normalizeUnit("毫升")).isEqualTo("ml");
        assertThat(IngredientCategory.normalizeUnit("公斤")).isEqualTo("kg");
        assertThat(IngredientCategory.normalizeUnit("少许")).isEqualTo("适量");
        assertThat(IngredientCategory.normalizeUnit("根")).isEqualTo("根");
    }
}
