package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.common.UserContext;
import com.recipeai.dto.match.IngredientMatchRequest;
import com.recipeai.dto.match.IngredientMatchResponse;
import com.recipeai.service.IngredientMatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class IngredientMatchController {

    private final IngredientMatchService ingredientMatchService;

    @PostMapping("/by-ingredients")
    public ApiResponse<IngredientMatchResponse> byIngredients(
            @Valid @RequestBody IngredientMatchRequest request) {
        // 游客可体验本地食材匹配（只查菜谱，不涉及账号数据）。
        return ApiResponse.ok(ingredientMatchService.match(UserContext.currentUserIdOrNull(), request));
    }
}
