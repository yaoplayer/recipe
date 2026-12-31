package com.recipeai.llm;

import com.recipeai.common.RecipeUtils;
import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedNutrition;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GeneratedStep;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** 对解析后的菜谱做轻量清洗：去空白、统一难度枚举、限制标签数量等。 */
@Component
public class RecipeNormalizer {

    public GeneratedRecipe normalize(GeneratedRecipe raw) {
        if (raw == null) {
            return null;
        }
        List<String> tags = RecipeUtils.splitTags(RecipeUtils.joinTags(raw.tags()));
        List<String> tips = RecipeUtils.splitTips(RecipeUtils.joinTips(raw.tips()));

        List<GeneratedIngredient> ingredients = new ArrayList<>();
        if (raw.ingredients() != null) {
            for (GeneratedIngredient item : raw.ingredients()) {
                if (item == null) {
                    ingredients.add(new GeneratedIngredient(null, null, null, null));
                    continue;
                }
                String name = RecipeUtils.cleanText(item.name(), 60);
                String unit = RecipeUtils.cleanText(item.unit(), 20);
                if ((unit == null || unit.isBlank()) && item.amount() == null) {
                    unit = "适量";
                }
                ingredients.add(new GeneratedIngredient(name, item.amount(), unit,
                        RecipeUtils.cleanText(item.note(), 120)));
            }
        }

        List<GeneratedStep> steps = new ArrayList<>();
        if (raw.steps() != null) {
            for (GeneratedStep step : raw.steps()) {
                if (step == null) {
                    steps.add(new GeneratedStep(null, null));
                } else {
                    steps.add(new GeneratedStep(RecipeUtils.cleanText(step.action(), 500), step.durationMinutes()));
                }
            }
        }

        GeneratedNutrition nutrition = null;
        if (raw.nutrition() != null) {
            GeneratedNutrition n = raw.nutrition();
            nutrition = new GeneratedNutrition(n.caloriesPerServing(),
                    roundOne(n.proteinPerServing()), roundOne(n.fatPerServing()), roundOne(n.carbsPerServing()));
        }

        return new GeneratedRecipe(
                RecipeUtils.cleanText(raw.title(), 40),
                RecipeUtils.cleanText(raw.summary(), 240),
                RecipeUtils.cleanText(raw.cuisine(), 30),
                RecipeUtils.normalizeDifficulty(raw.difficulty()),
                raw.prepMinutes(), raw.cookMinutes(), raw.servings(),
                tags, ingredients, steps, tips, nutrition
        );
    }

    private BigDecimal roundOne(BigDecimal value) {
        return value == null ? null : value.setScale(1, RoundingMode.HALF_UP);
    }
}
