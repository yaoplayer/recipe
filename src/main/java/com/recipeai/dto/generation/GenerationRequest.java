package com.recipeai.dto.generation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record GenerationRequest(
        @NotBlank(message = "请告诉 AI 你想做什么菜")
        @Size(max = 100, message = "菜品想法不能超过 100 个字")
        String idea,

        @Size(max = 12, message = "现有食材最多填写 12 项")
        List<@Size(max = 30, message = "单个食材名称不能超过 30 个字") String> ingredients,

        @Size(max = 30, message = "菜系不能超过 30 个字")
        String cuisine,

        @Size(max = 30, message = "口味不能超过 30 个字")
        String taste,

        String difficulty,

        @Min(value = 1, message = "份数至少为 1")
        @Max(value = 12, message = "份数不能超过 12")
        Integer servings,

        @Min(value = 50, message = "热量目标至少为 50 kcal")
        @Max(value = 3000, message = "热量目标不能超过 3000 kcal")
        Integer maxCalories,

        @Min(value = 5, message = "时长限制至少为 5 分钟")
        @Max(value = 720, message = "时长限制不能超过 720 分钟")
        Integer maxMinutes,

        @Size(max = 20, message = "餐次不能超过 20 个字")
        String mealType,

        @Size(max = 8, message = "饮食限制最多选择 8 项")
        List<@Size(max = 20, message = "单个饮食限制不能超过 20 个字") String> dietary,

        @Size(max = 12, message = "忌口食材最多填写 12 项")
        List<@Size(max = 30, message = "单个忌口食材不能超过 30 个字") String> avoid,

        @Size(max = 300, message = "补充要求不能超过 300 个字")
        String extra,

        @jakarta.validation.constraints.Pattern(regexp = "zh|en", message = "输出语言只支持 zh 或 en")
        String lang
) {
}
