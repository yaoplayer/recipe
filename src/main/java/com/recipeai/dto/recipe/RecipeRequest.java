package com.recipeai.dto.recipe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record RecipeRequest(
        @NotBlank(message = "菜谱标题不能为空")
        @Size(max = 80, message = "菜谱标题不能超过 80 个字")
        String title,

        @Size(max = 500, message = "简介不能超过 500 个字")
        String summary,

        @Size(max = 30, message = "菜系不能超过 30 个字")
        String cuisine,

        String difficulty,

        @Min(value = 0, message = "准备时间不能为负数")
        @Max(value = 1440, message = "准备时间不能超过 1440 分钟")
        Integer prepMinutes,

        @Min(value = 0, message = "烹饪时间不能为负数")
        @Max(value = 1440, message = "烹饪时间不能超过 1440 分钟")
        Integer cookMinutes,

        @Min(value = 1, message = "份数至少为 1")
        @Max(value = 20, message = "份数不能超过 20")
        Integer servings,

        @Min(value = 0, message = "热量不能为负数")
        @Max(value = 5000, message = "每份热量不能超过 5000 kcal")
        Integer caloriesPerServing,

        @DecimalMin(value = "0", message = "蛋白质不能为负数")
        @DecimalMax(value = "1000", message = "蛋白质数值不合理")
        BigDecimal proteinPerServing,

        @DecimalMin(value = "0", message = "脂肪不能为负数")
        @DecimalMax(value = "1000", message = "脂肪数值不合理")
        BigDecimal fatPerServing,

        @DecimalMin(value = "0", message = "碳水不能为负数")
        @DecimalMax(value = "1000", message = "碳水数值不合理")
        BigDecimal carbsPerServing,

        @Size(max = 10, message = "标签最多 10 个")
        List<@Size(max = 20, message = "单个标签不能超过 20 个字") String> tags,

        @Size(max = 10, message = "小贴士最多 10 条")
        List<@Size(max = 300, message = "单条小贴士不能超过 300 个字") String> tips,

        @NotEmpty(message = "至少需要一种食材")
        @Size(max = 40, message = "食材最多 40 项")
        List<@Valid IngredientInput> ingredients,

        @NotEmpty(message = "至少需要一个步骤")
        @Size(max = 30, message = "步骤最多 30 步")
        List<@Valid StepInput> steps
) {
}
