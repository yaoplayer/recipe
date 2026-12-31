package com.recipeai.dto.recipe;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StepInput(
        @NotBlank(message = "步骤内容不能为空")
        @Size(max = 500, message = "单条步骤不能超过 500 个字")
        String action,

        @Min(value = 0, message = "步骤时长不能为负数")
        @Max(value = 1440, message = "步骤时长不能超过 1440 分钟")
        Integer durationMinutes
) {
}
