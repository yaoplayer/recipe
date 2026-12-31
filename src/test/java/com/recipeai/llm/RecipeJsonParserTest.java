package com.recipeai.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.dto.generation.GeneratedRecipe;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecipeJsonParserTest {

    private final RecipeJsonParser parser = new RecipeJsonParser(new ObjectMapper());

    @Test
    void parsesPlainJsonFromModel() {
        String json = """
                {
                  "title": "番茄炒蛋",
                  "summary": "酸甜开胃的国民家常菜，十分钟就能端上桌。",
                  "cuisine": "家常菜",
                  "difficulty": "简单",
                  "prepMinutes": 5,
                  "cookMinutes": 10,
                  "servings": 2,
                  "tags": ["快手菜", "下饭菜"],
                  "ingredients": [
                    {"name": "番茄", "amount": 2, "unit": "个", "note": "切块"},
                    {"name": "盐", "amount": null, "unit": "适量", "note": null}
                  ],
                  "steps": [
                    {"action": "番茄切块，鸡蛋打散。", "durationMinutes": 3},
                    {"action": "热锅倒油，先炒鸡蛋再炒番茄。", "durationMinutes": 5}
                  ],
                  "tips": ["番茄选熟透的更容易出汁。"],
                  "nutrition": {"caloriesPerServing": 250, "proteinPerServing": 14.0,
                                "fatPerServing": 18.0, "carbsPerServing": 10.0}
                }
                """;

        GeneratedRecipe recipe = parser.parse(json);

        assertThat(recipe.title()).isEqualTo("番茄炒蛋");
        assertThat(recipe.servings()).isEqualTo(2);
        assertThat(recipe.ingredients()).hasSize(2);
        assertThat(recipe.ingredients().get(0).amount()).isEqualByComparingTo("2");
        assertThat(recipe.ingredients().get(1).amount()).isNull();
        assertThat(recipe.ingredients().get(1).unit()).isEqualTo("适量");
        assertThat(recipe.steps()).hasSize(2);
        assertThat(recipe.steps().get(0).durationMinutes()).isEqualTo(3);
        assertThat(recipe.tags()).containsExactly("快手菜", "下饭菜");
        assertThat(recipe.nutrition().caloriesPerServing()).isEqualTo(250);
        assertThat(recipe.nutrition().proteinPerServing()).isEqualByComparingTo("14.0");
    }

    @Test
    void toleratesCodeFenceExplanationsAndNaturalLanguageNumbers() {
        String content = """
                好的，这是为你生成的菜谱：
                ```json
                {
                  "title": "清蒸鲈鱼",
                  "summary": "清鲜嫩滑的蒸鱼。",
                  "cuisine": "粤菜",
                  "difficulty": "中等",
                  "prepMinutes": "约 10 分钟",
                  "cookMinutes": 12,
                  "servings": "2 人份",
                  "tags": ["宴客", "高蛋白", 3],
                  "ingredients": [
                    {"name": "鲈鱼", "amount": "1条", "unit": "", "note": "处理干净"},
                    {"name": "盐", "amount": "少许", "unit": "", "note": null}
                  ],
                  "steps": [
                    "鲈鱼洗净改刀，抹盐腌制。",
                    {"action": "水开后大火蒸 8 分钟，淋上蒸鱼豉油。", "durationMinutes": "8 分钟"}
                  ],
                  "tips": "蒸好后再淋热油。",
                  "nutrition": {"caloriesPerServing": "约 230 kcal", "proteinPerServing": "30g",
                                "fatPerServing": 10, "carbsPerServing": "5.0"}
                }
                ```
                希望你喜欢！
                """;

        GeneratedRecipe recipe = parser.parse(content);

        assertThat(recipe.title()).isEqualTo("清蒸鲈鱼");
        assertThat(recipe.prepMinutes()).isEqualTo(10);
        assertThat(recipe.servings()).isEqualTo(2);
        assertThat(recipe.ingredients().get(0).amount()).isEqualByComparingTo("1");
        assertThat(recipe.ingredients().get(0).unit()).isEqualTo("条");
        assertThat(recipe.ingredients().get(1).amount()).isNull();
        assertThat(recipe.ingredients().get(1).unit()).isEqualTo("适量");
        assertThat(recipe.steps().get(0).action()).contains("改刀");
        assertThat(recipe.steps().get(1).durationMinutes()).isEqualTo(8);
        assertThat(recipe.tips()).containsExactly("蒸好后再淋热油。");
        assertThat(recipe.nutrition().caloriesPerServing()).isEqualTo(230);
        assertThat(recipe.nutrition().proteinPerServing()).isEqualByComparingTo("30");
        assertThat(recipe.tags()).contains("宴客", "高蛋白", "3");
    }

    @Test
    void supportsAmountObjectsAndTopLevelNutritionAliases() {
        String json = """
                {
                  "title": "凉拌黄瓜",
                  "summary": "清爽开胃。",
                  "cuisine": "家常菜",
                  "difficulty": "简单",
                  "prepMinutes": 5,
                  "cookMinutes": 0,
                  "servings": 1,
                  "ingredients": [
                    {"name": "黄瓜", "amount": {"value": 2, "unit": "根"}, "unit": "", "note": ""},
                    {"name": "香醋", "amount": 15, "unit": "ml", "note": ""}
                  ],
                  "steps": ["黄瓜拍碎切段。", "加入香醋拌匀。"],
                  "calories": "约 95 kcal",
                  "protein": 2.1,
                  "fat": 6,
                  "carbs": 8.3
                }
                """;

        GeneratedRecipe recipe = parser.parse(json);

        assertThat(recipe.ingredients().get(0).amount()).isEqualByComparingTo("2");
        assertThat(recipe.ingredients().get(0).unit()).isEqualTo("根");
        assertThat(recipe.steps()).hasSize(2);
        assertThat(recipe.steps().get(0).durationMinutes()).isNull();
        assertThat(recipe.nutrition().caloriesPerServing()).isEqualTo(95);
        assertThat(recipe.nutrition().proteinPerServing()).isEqualByComparingTo(new BigDecimal("2.1"));
        assertThat(recipe.nutrition().fatPerServing()).isEqualByComparingTo("6");
        assertThat(recipe.nutrition().carbsPerServing()).isEqualByComparingTo("8.3");
    }

    @Test
    void rejectsMissingJsonOrMissingRequiredArrays() {
        assertThatThrownBy(() -> parser.parse("抱歉，我无法生成这道菜。"))
                .isInstanceOf(RecipeFormatException.class)
                .hasMessageContaining("JSON");

        assertThatThrownBy(() -> parser.parse("{\"title\": \"x\", \"ingredients\": [}"))
                .isInstanceOf(RecipeFormatException.class)
                .hasMessageContaining("合法 JSON");

        assertThatThrownBy(() -> parser.parse("{\"title\":\"只有标题\"}"))
                .isInstanceOf(RecipeFormatException.class)
                .hasMessageContaining("ingredients");

        assertThatThrownBy(() -> parser.parse("""
                {"title":"x","ingredients":[],"steps":[{"action":""}]}
                """))
                .isInstanceOf(RecipeFormatException.class)
                .hasMessageContaining("action");
    }

    @Test
    void emptyContentIsRejected() {
        assertThatThrownBy(() -> parser.parse("  "))
                .isInstanceOf(RecipeFormatException.class)
                .hasMessageContaining("为空");
    }
}
