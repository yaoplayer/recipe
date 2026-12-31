package com.recipeai.dto.match;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record IngredientMatchRequest(
        @NotEmpty(message = "请至少添加一种冰箱里的食材")
        @Size(max = 20, message = "现有食材最多填写 20 项")
        List<@NotBlank(message = "食材名称不能为空")
             @Size(max = 30, message = "单个食材名称不能超过 30 个字") String> ingredients,

        @Size(max = 8, message = "饮食限制最多选择 8 项")
        List<@Size(max = 20, message = "单个饮食限制不能超过 20 个字") String> dietary,

        @Size(max = 12, message = "忌口食材最多填写 12 项")
        List<@Size(max = 30, message = "单个忌口食材不能超过 30 个字") String> avoid,

        @Min(value = 3, message = "至少返回 3 条推荐")
        @Max(value = 24, message = "最多返回 24 条推荐")
        Integer limit
) {
}
