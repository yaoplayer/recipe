package com.recipeai.dto.revision;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RevisionRequest(
        @NotBlank(message = "请告诉拾味想怎么改这道菜")
        @Size(max = 300, message = "改写要求不能超过 300 个字")
        String instruction,

        @jakarta.validation.constraints.Pattern(regexp = "zh|en", message = "输出语言只支持 zh 或 en")
        String lang
) {
}
