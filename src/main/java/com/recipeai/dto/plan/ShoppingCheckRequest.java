package com.recipeai.dto.plan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShoppingCheckRequest(
        @NotBlank(message = "购物项标识不能为空")
        @Size(max = 300, message = "购物项标识过长")
        String key,
        boolean checked
) {
}
