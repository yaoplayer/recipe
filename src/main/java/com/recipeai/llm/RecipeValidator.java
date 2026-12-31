package com.recipeai.llm;

import com.recipeai.common.RecipeUtils;
import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedNutrition;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GeneratedStep;
import com.recipeai.dto.generation.GenerationRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Component
public class RecipeValidator {

    public List<String> validate(GeneratedRecipe recipe, GenerationRequest request) {
        List<String> errors = new ArrayList<>();
        if (recipe == null) {
            errors.add("菜谱内容为空");
            return errors;
        }

        if (isBlank(recipe.title())) {
            errors.add("缺少菜名 title");
        } else if (recipe.title().length() > 40) {
            errors.add("菜名 title 不能超过 40 个字");
        }
        if (isBlank(recipe.summary())) {
            errors.add("缺少简介 summary");
        } else if (recipe.summary().length() > 240) {
            errors.add("简介 summary 不能超过 240 个字");
        }
        if (isBlank(recipe.cuisine())) {
            errors.add("缺少菜系 cuisine");
        }
        if (isBlank(recipe.difficulty())) {
            errors.add("缺少难度 difficulty");
        }

        Integer prep = recipe.prepMinutes();
        Integer cook = recipe.cookMinutes();
        boolean prepValid = prep != null && prep >= 0 && prep <= 1440;
        boolean cookValid = cook != null && cook >= 0 && cook <= 1440;
        if (prep == null) {
            errors.add("缺少准备时间 prepMinutes");
        } else if (prep < 0 || prep > 1440) {
            errors.add("准备时间 prepMinutes 应在 0 到 1440 分钟之间");
        }
        if (cook == null) {
            errors.add("缺少烹饪时间 cookMinutes");
        } else if (cook < 0 || cook > 1440) {
            errors.add("烹饪时间 cookMinutes 应在 0 到 1440 分钟之间");
        }

        Integer servings = recipe.servings();
        if (servings == null) {
            errors.add("缺少用餐人数 servings");
        } else if (servings < 1 || servings > 20) {
            errors.add("用餐人数 servings 应在 1 到 20 之间");
        }

        List<GeneratedIngredient> ingredients = recipe.ingredients();
        if (ingredients == null || ingredients.isEmpty()) {
            errors.add("缺少食材列表 ingredients");
        } else {
            if (ingredients.size() < 2) {
                errors.add("至少需要 2 种食材");
            }
            if (ingredients.size() > 40) {
                errors.add("食材数量不能超过 40 项");
            }
            for (int i = 0; i < ingredients.size(); i++) {
                GeneratedIngredient item = ingredients.get(i);
                if (item == null || isBlank(item.name())) {
                    errors.add("第 " + (i + 1) + " 项食材缺少名称");
                    continue;
                }
                if (item.name().length() > 60) {
                    errors.add("食材「" + item.name() + "」名称过长");
                }
                if (item.amount() != null
                        && (item.amount().compareTo(BigDecimal.ZERO) <= 0
                        || item.amount().compareTo(BigDecimal.valueOf(100_000)) > 0)) {
                    errors.add("食材「" + item.name() + "」的用量必须大于 0 且合理");
                }
                if (isBlank(item.unit())) {
                    errors.add("食材「" + item.name() + "」缺少单位 unit（无法量化时 amount 为 null、unit 写“适量”）");
                }
                if (item.note() != null && item.note().length() > 120) {
                    errors.add("食材「" + item.name() + "」的备注过长");
                }
            }
        }

        List<GeneratedStep> steps = recipe.steps();
        if (steps == null || steps.isEmpty()) {
            errors.add("缺少步骤列表 steps");
        } else {
            if (steps.size() < 2) {
                errors.add("至少需要 2 个步骤");
            }
            if (steps.size() > 30) {
                errors.add("步骤数量不能超过 30 步");
            }
            for (int i = 0; i < steps.size(); i++) {
                GeneratedStep step = steps.get(i);
                if (step == null || isBlank(step.action())) {
                    errors.add("第 " + (i + 1) + " 步缺少操作内容 action");
                    continue;
                }
                if (step.action().length() > 500) {
                    errors.add("第 " + (i + 1) + " 步内容过长");
                }
                if (step.durationMinutes() != null && (step.durationMinutes() < 0 || step.durationMinutes() > 1440)) {
                    errors.add("第 " + (i + 1) + " 步的时长不合理");
                }
            }
        }

        if (recipe.tags() != null && recipe.tags().size() > 10) {
            errors.add("标签 tags 不能超过 10 个");
        }
        if (recipe.tips() != null && recipe.tips().size() > 10) {
            errors.add("小贴士 tips 不能超过 10 条");
        }

        GeneratedNutrition nutrition = recipe.nutrition();
        Integer calories = nutrition == null ? null : nutrition.caloriesPerServing();
        if (calories == null) {
            errors.add("缺少每份热量估算 nutrition.caloriesPerServing");
        } else if (calories < 10 || calories > 5000) {
            errors.add("每份热量估算应在 10 到 5000 kcal 之间");
        }
        if (nutrition != null) {
            validateMacro(errors, "蛋白质 proteinPerServing", nutrition.proteinPerServing());
            validateMacro(errors, "脂肪 fatPerServing", nutrition.fatPerServing());
            validateMacro(errors, "碳水 carbsPerServing", nutrition.carbsPerServing());
        }

        if (request != null) {
            int desiredServings = RecipeUtils.nvl(request.servings(), 2);
            if (servings != null && servings != desiredServings) {
                errors.add("用餐人数应为 " + desiredServings + " 人份，实际为 " + servings + " 人份");
            }
            if (RecipeUtils.isDifficultySpecified(request.difficulty())
                    && !RecipeUtils.normalizeDifficulty(request.difficulty())
                    .equals(RecipeUtils.normalizeDifficulty(recipe.difficulty()))) {
                errors.add("难度应为「" + RecipeUtils.normalizeDifficulty(request.difficulty())
                        + "」，实际为「" + RecipeUtils.normalizeDifficulty(recipe.difficulty()) + "」");
            }
            if (request.maxCalories() != null && calories != null && calories > request.maxCalories()) {
                errors.add("每份热量约 " + calories + " kcal，超过上限 " + request.maxCalories() + " kcal，请调整食材或做法");
            }
            if (request.maxMinutes() != null && prepValid && cookValid
                    && prep + cook > request.maxMinutes()) {
                errors.add("准备与烹饪总时长约 " + (prep + cook) + " 分钟，超过上限 "
                        + request.maxMinutes() + " 分钟，请精简步骤");
            }
            errors.addAll(DietaryRules.violations(coreText(recipe), request.dietary(), request.avoid()));
        }
        return errors;
    }

    private void validateMacro(List<String> errors, String label, BigDecimal value) {
        if (value != null && (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.valueOf(1000)) > 0)) {
            errors.add(label + " 数值不合理");
        }
    }

    /** 用于饮食限制校验的菜谱核心文本：标题、简介、食材（含备注）与步骤。 */
    public static String coreText(GeneratedRecipe recipe) {
        StringBuilder sb = new StringBuilder();
        if (recipe == null) {
            return "";
        }
        append(sb, recipe.title());
        append(sb, recipe.summary());
        if (recipe.ingredients() != null) {
            for (GeneratedIngredient item : recipe.ingredients()) {
                if (item != null) {
                    append(sb, item.name());
                    append(sb, item.note());
                    append(sb, item.unit());
                }
            }
        }
        if (recipe.steps() != null) {
            for (GeneratedStep step : recipe.steps()) {
                if (step != null) {
                    append(sb, step.action());
                }
            }
        }
        return sb.toString();
    }

    private static void append(StringBuilder sb, String value) {
        if (value != null && !value.isBlank()) {
            sb.append(value).append('\n');
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
