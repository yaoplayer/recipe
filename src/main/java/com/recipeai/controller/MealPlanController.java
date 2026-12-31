package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.common.UserContext;
import com.recipeai.dto.plan.MealPlanDetail;
import com.recipeai.dto.plan.MealPlanRequest;
import com.recipeai.dto.plan.MealPlanSummary;
import com.recipeai.dto.plan.ReplaceMealRequest;
import com.recipeai.dto.plan.ShoppingCheckRequest;
import com.recipeai.dto.plan.ShoppingList;
import com.recipeai.service.MealPlanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/meal-plans")
@RequiredArgsConstructor
public class MealPlanController {

    private final MealPlanService mealPlanService;

    @GetMapping
    public ApiResponse<List<MealPlanSummary>> list() {
        return ApiResponse.ok(mealPlanService.listPlans(UserContext.currentUser().getId()));
    }

    @PostMapping
    public ApiResponse<MealPlanDetail> create(@Valid @RequestBody MealPlanRequest request) {
        return ApiResponse.ok(mealPlanService.createPlan(UserContext.currentUser().getId(), request));
    }

    @GetMapping("/{id}")
    public ApiResponse<MealPlanDetail> detail(@PathVariable Long id) {
        return ApiResponse.ok(mealPlanService.getPlan(UserContext.currentUser().getId(), id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        mealPlanService.deletePlan(UserContext.currentUser().getId(), id);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/shopping-list")
    public ApiResponse<ShoppingList> shoppingList(@PathVariable Long id) {
        return ApiResponse.ok(mealPlanService.getShoppingList(UserContext.currentUser().getId(), id));
    }

    @PostMapping("/{id}/replace-meal")
    public ApiResponse<MealPlanDetail> replaceMeal(@PathVariable Long id,
                                                   @Valid @RequestBody ReplaceMealRequest request) {
        return ApiResponse.ok(mealPlanService.replaceMeal(UserContext.currentUser().getId(), id,
                request.dayNo(), request.mealType()));
    }

    @PostMapping("/{id}/shopping-list/check")
    public ApiResponse<Void> check(@PathVariable Long id,
                                   @Valid @RequestBody ShoppingCheckRequest request) {
        mealPlanService.setShoppingChecked(UserContext.currentUser().getId(), id,
                request.key(), request.checked());
        return ApiResponse.ok();
    }
}
