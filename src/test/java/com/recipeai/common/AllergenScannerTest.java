package com.recipeai.common;

import com.recipeai.dto.recipe.AllergenView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AllergenScannerTest {

    private List<String> codes(String... texts) {
        return AllergenScanner.scan(texts).stream().map(AllergenView::code).toList();
    }

    @Test
    void detectsChineseAllergensFromTitleAndIngredients() {
        List<String> codes = codes("番茄炒蛋", "鸡蛋|3|个|打散", "生抽|10|ml|", "小麦面粉|100|g|");
        assertThat(codes).contains("egg", "soy", "gluten");
        assertThat(codes).doesNotContain("dairy", "peanut", "fish");
    }

    @Test
    void detectsEnglishAllergensAndAvoidsPlantMilkFalsePositives() {
        assertThat(codes("Pad Thai", "2 tbsp coconut milk", "1 tbsp fish sauce", "roasted peanuts"))
                .contains("fish", "peanut")
                .doesNotContain("dairy", "egg", "gluten");
        assertThat(codes("Breakfast bowl", "1 cup soy milk", "1/2 cup rolled oats", "banana"))
                .contains("soy", "gluten")
                .doesNotContain("dairy");
        assertThat(codes("Shrimp fried rice", "200 g shrimp", "2 eggs", "cooked rice"))
                .contains("crustacean", "egg");
    }

    @Test
    void fishFragrantDishDoesNotTriggerFishAllergen() {
        List<String> codes = codes("鱼香茄子", "茄子|2|个|", "蒜|3|瓣|", "米醋|15|ml|");
        assertThat(codes).doesNotContain("fish");
        assertThat(codes).isEmpty();
    }

    @Test
    void emptyInputReturnsEmptyList() {
        assertThat(AllergenScanner.scan((String) null)).isEmpty();
        assertThat(AllergenScanner.scan(new String[]{"", "   "})).isEmpty();
    }
}
