package com.recipeai.dto.recipe;

/** 过敏原提示：code 为稳定标识，name 为中文标签，nameEn 为英文标签。 */
public record AllergenView(String code, String name, String nameEn) {
}
