package com.recipeai.dto.recipe;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record IngredientInput(
        @NotBlank(message = "食材名称不能为空")
        @Size(max = 60, message = "食材名称不能超过 60 个字")
        String name,

        @DecimalMin(value = "0", inclusive = false, message = "食材用量必须大于 0")
        BigDecimal amount,

        @Size(max = 20, message = "单位不能超过 20 个字")
        String unit,

        @Size(max = 120, message = "食材备注不能超过 120 个字")
        String note
) {
}
