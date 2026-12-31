package com.recipeai.common;

import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.llm.MockRecipeLibrary;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class IngredientNutritionTableTest {

    @Test
    void everySeedIngredientCanBeLookedUp() {
        for (MockRecipeLibrary.Blueprint blueprint : MockRecipeLibrary.blueprints()) {
            GeneratedRecipe recipe = blueprint.recipe();
            for (GeneratedIngredient ingredient : recipe.ingredients()) {
                assertThat(IngredientNutritionTable.find(ingredient.name()))
                        .as("食材「%s」应在营养成分表中", ingredient.name())
                        .isNotNull();
            }
        }
    }

    @Test
    void convertsCommonUnitsToGrams() {
        assertThat(IngredientNutritionTable.gramsOf(
                IngredientNutritionTable.find("鸡蛋"), new BigDecimal("2"), "个")).isEqualTo(100.0);
        assertThat(IngredientNutritionTable.gramsOf(
                IngredientNutritionTable.find("食用油"), new BigDecimal("10"), "ml")).isEqualTo(10.0);
        assertThat(IngredientNutritionTable.gramsOf(
                IngredientNutritionTable.find("盐"), new BigDecimal("3"), "g")).isEqualTo(3.0);
        assertThat(IngredientNutritionTable.gramsOf(
                IngredientNutritionTable.find("番茄"), BigDecimal.ONE, "适量")).isNull();
    }

    @Test
    void aliasesAndAmountValidationWork() {
        assertThat(IngredientNutritionTable.find("西红柿")).isNotNull();
        assertThat(IngredientNutritionTable.find("不存在的食材")).isNull();
        assertThat(IngredientNutritionTable.gramsOf(
                IngredientNutritionTable.find("鸡蛋"), new BigDecimal("-1"), "个")).isNull();
    }
}
