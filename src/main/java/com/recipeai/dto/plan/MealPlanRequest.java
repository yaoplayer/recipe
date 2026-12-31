package com.recipeai.dto.plan;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record MealPlanRequest(
        @Size(max = 60, message = "餐单名称不能超过 60 个字") String name,

        LocalDate startDate,

        @Min(value = 1, message = "餐单天数至少为 1 天")
        @Max(value = 14, message = "餐单天数不能超过 14 天")
        Integer days,

        @Min(value = 1, message = "用餐人数至少为 1 人")
        @Max(value = 10, message = "用餐人数不能超过 10 人")
        Integer servings,

        @Min(value = 800, message = "每日热量目标至少为 800 kcal")
        @Max(value = 5000, message = "每日热量目标不能超过 5000 kcal")
        Integer targetCalories,

        @Size(max = 30, message = "菜系不能超过 30 个字") String cuisine,

        @Size(max = 12, message = "饮食限制最多选择 12 项")
        List<@Size(max = 20, message = "单个饮食限制不能超过 20 个字") String> dietary,

        @Size(max = 12, message = "忌口食材最多填写 12 项")
        List<@Size(max = 30, message = "单个忌口食材不能超过 30 个字") String> avoid
) {
}
