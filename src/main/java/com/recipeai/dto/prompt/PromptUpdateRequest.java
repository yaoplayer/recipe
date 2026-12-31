package com.recipeai.dto.prompt;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PromptUpdateRequest(
        @NotBlank(message = "模板名称不能为空")
        @Size(max = 60, message = "模板名称不能超过 60 个字")
        String name,

        @NotBlank(message = "系统提示词不能为空")
        @Size(max = 12000, message = "系统提示词不能超过 12000 个字符")
        String systemPrompt,

        @NotBlank(message = "用户提示词模板不能为空")
        @Size(max = 8000, message = "用户提示词模板不能超过 8000 个字符")
        String userPromptTemplate,

        @DecimalMin(value = "0.0", message = "temperature 不能小于 0")
        @DecimalMax(value = "1.5", message = "temperature 不能大于 1.5")
        BigDecimal temperature,

        @Min(value = 200, message = "maxTokens 不能小于 200")
        @Max(value = 8000, message = "maxTokens 不能大于 8000")
        Integer maxTokens
) {
}
