package com.recipeai.dto.match;

import java.util.List;

public record IngredientMatchResponse(
        List<String> inputIngredients,
        int scannedRecipes,
        List<IngredientMatchItem> matches
) {
}
