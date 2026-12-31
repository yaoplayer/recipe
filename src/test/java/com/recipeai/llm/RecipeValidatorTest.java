package com.recipeai.llm;

import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedNutrition;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GeneratedStep;
import com.recipeai.dto.generation.GenerationRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RecipeValidatorTest {

    private final RecipeValidator validator = new RecipeValidator();
    private final RecipeNormalizer normalizer = new RecipeNormalizer();

    private GeneratedRecipe validRecipe() {
        return new GeneratedRecipe(
                "番茄炒蛋",
                "番茄炒出沙、鸡蛋滑嫩的家常快手菜，酸甜开胃。",
                "家常菜",
                "简单",
                5, 10, 2,
                List.of("快手菜", "蛋奶素"),
                List.of(
                        new GeneratedIngredient("番茄", new BigDecimal("2"), "个", "切块"),
                        new GeneratedIngredient("鸡蛋", new BigDecimal("3"), "个", "打散")),
                List.of(
                        new GeneratedStep("番茄切块，鸡蛋打散。", 3),
                        new GeneratedStep("热锅倒油，先炒鸡蛋再炒番茄。", 5)),
                List.of("番茄选熟透的更容易出汁。"),
                new GeneratedNutrition(250, new BigDecimal("14.0"), new BigDecimal("18.0"), new BigDecimal("10.0"))
        );
    }

    private GenerationRequest request(Integer servings, String difficulty, Integer maxCalories,
                                      Integer maxMinutes, List<String> dietary, List<String> avoid) {
        return new GenerationRequest("番茄炒蛋", List.of(), null, null, difficulty, servings,
                maxCalories, maxMinutes, null, dietary, avoid, null, "zh");
    }

    @Test
    void acceptsAWellFormedRecipeThatMeetsTheRequest() {
        GenerationRequest request = request(2, "简单", 300, 20, List.of("素食"), List.of("花生"));

        assertThat(validator.validate(normalizer.normalize(validRecipe()), request)).isEmpty();
    }

    @Test
    void reportsServingsDifficultyCaloriesAndTimeViolations() {
        GenerationRequest request = request(4, "进阶", 100, 10, List.of(), List.of());

        List<String> errors = validator.validate(validRecipe(), request);
        String joined = String.join("；", errors);

        assertThat(joined).contains("用餐人数应为 4 人份").contains("难度应为「进阶」")
                .contains("超过上限 100 kcal").contains("总时长约 15 分钟").contains("超过上限 10 分钟");
    }

    @Test
    void reportsAvoidTermsAndVeganViolations() {
        List<String> avoidErrors = validator.validate(validRecipe(),
                request(2, null, null, null, List.of(), List.of("番茄")));
        assertThat(avoidErrors).anyMatch(error -> error.contains("忌口食材「番茄」"));

        List<String> veganErrors = validator.validate(validRecipe(),
                request(2, null, null, null, List.of("纯素"), List.of()));
        assertThat(veganErrors).anyMatch(error -> error.contains("纯素"));
        assertThat(String.join("；", veganErrors)).contains("鸡蛋");
    }

    @Test
    void reportsStructuralProblemsInsteadOfThrowing() {
        GeneratedRecipe broken = new GeneratedRecipe(
                " ", null, null, null, -1, null, 0, List.of(),
                List.of(new GeneratedIngredient("盐", BigDecimal.ZERO, null, null)),
                List.of(new GeneratedStep(" ", -5)),
                List.of(), new GeneratedNutrition(null, new BigDecimal("-1"), null, null));

        String joined = String.join("；", validator.validate(broken, null));

        assertThat(joined).contains("缺少菜名").contains("缺少简介").contains("缺少菜系").contains("缺少难度")
                .contains("准备时间 prepMinutes 应在 0 到 1440 分钟之间")
                .contains("缺少烹饪时间").contains("至少需要 2 种食材")
                .contains("至少需要 2 个步骤").contains("缺少每份热量估算").contains("用量必须大于 0");
    }

    @Test
    void normalizerCleansTextLimitsListsAndRoundsMacros() {
        GeneratedRecipe raw = new GeneratedRecipe(
                "  番茄炒蛋  ", "  简介  ", "家常菜", "容易上手", 5, 10, 2,
                List.of("快手菜", "快手菜", "下饭菜", "x1", "x2", "x3", "x4", "x5", "x6", "x7", "x8", "x9"),
                List.of(
                        new GeneratedIngredient(" 番茄 ", new BigDecimal("2"), "", " 切块 "),
                        new GeneratedIngredient("盐", null, "", "")),
                List.of(new GeneratedStep("  步骤一  ", 2), new GeneratedStep("步骤二", 3)),
                List.of("贴士一", "贴士二"),
                new GeneratedNutrition(250, new BigDecimal("18.456"), new BigDecimal("7.1"), new BigDecimal("9.04")));

        GeneratedRecipe normalized = normalizer.normalize(raw);

        assertThat(normalized.title()).isEqualTo("番茄炒蛋");
        assertThat(normalized.summary()).isEqualTo("简介");
        assertThat(normalized.difficulty()).isEqualTo("简单");
        assertThat(normalized.tags()).hasSize(10).doesNotHaveDuplicates();
        assertThat(normalized.ingredients().get(0).name()).isEqualTo("番茄");
        assertThat(normalized.ingredients().get(1).unit()).isEqualTo("适量");
        assertThat(normalized.steps().get(0).action()).isEqualTo("步骤一");
        assertThat(normalized.nutrition().proteinPerServing()).isEqualByComparingTo("18.5");
        assertThat(normalized.nutrition().fatPerServing()).isEqualByComparingTo("7.1");
        assertThat(normalized.nutrition().carbsPerServing()).isEqualByComparingTo("9.0");
    }

    @Test
    void allBuiltInBlueprintsPassStructuralValidation() {
        for (MockRecipeLibrary.Blueprint blueprint : MockRecipeLibrary.blueprints()) {
            GeneratedRecipe normalized = normalizer.normalize(blueprint.recipe());
            List<String> errors = validator.validate(normalized, null);
            assertThat(errors).as("blueprint %s", blueprint.recipe().title()).isEmpty();
        }
    }
}
