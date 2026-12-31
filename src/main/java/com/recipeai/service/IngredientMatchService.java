package com.recipeai.service;

import com.recipeai.common.IngredientCategory;
import com.recipeai.common.IngredientMatcher;
import com.recipeai.dto.match.IngredientMatchItem;
import com.recipeai.dto.match.IngredientMatchRequest;
import com.recipeai.dto.match.IngredientMatchResponse;
import com.recipeai.dto.recipe.IngredientView;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.dto.recipe.StepView;
import com.recipeai.llm.DietaryRules;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 冰箱食材匹配：用本地规则给菜谱打分，不调用大模型、不消耗 Token。
 * 只统计“主料”，盐、油、糖等常备调味料和清水不计入缺少食材。
 */
@Service
@RequiredArgsConstructor
public class IngredientMatchService {

    private final RecipeService recipeService;

    public IngredientMatchResponse match(Long userId, IngredientMatchRequest request) {
        List<String> inputs = distinct(request.ingredients());
        List<String> dietary = cleanList(request.dietary());
        List<String> avoid = cleanList(request.avoid());
        int limit = request.limit() == null ? 9 : Math.max(3, Math.min(24, request.limit()));

        List<RecipeDetail> all = recipeService.listAllDetails(userId);
        List<IngredientMatchItem> matchedItems = new ArrayList<>();
        int scanned = 0;
        for (RecipeDetail detail : all) {
            scanned++;
            if ((!dietary.isEmpty() || !avoid.isEmpty())
                    && !DietaryRules.isCompatible(coreText(detail), dietary, avoid)) {
                continue;
            }
            Set<String> mains = new LinkedHashSet<>();
            for (IngredientView ingredient : detail.ingredients()) {
                String name = ingredient.name();
                if (name == null || name.isBlank() || IngredientCategory.isPantry(name)) {
                    continue;
                }
                mains.add(name.trim());
            }
            if (mains.isEmpty()) {
                continue;
            }
            List<String> matched = new ArrayList<>();
            List<String> missing = new ArrayList<>();
            for (String main : mains) {
                if (IngredientMatcher.coveredByAny(main, inputs)) {
                    matched.add(main);
                } else {
                    missing.add(main);
                }
            }
            if (matched.isEmpty()) {
                continue;
            }
            int total = mains.size();
            int percent = (int) Math.round(matched.size() * 100.0 / total);
            matchedItems.add(new IngredientMatchItem(detail.id(), detail.title(), detail.summary(),
                    detail.cuisine(), detail.difficulty(), detail.totalMinutes(), detail.servings(),
                    detail.caloriesPerServing(), detail.tags(), detail.source(), percent,
                    matched.size(), total, matched, missing));
        }

        matchedItems.sort(Comparator
                .comparingInt(IngredientMatchItem::matchPercent).reversed()
                .thenComparingInt(item -> item.totalMainIngredients() - item.matchedCount())
                .thenComparing(Comparator.comparingInt(IngredientMatchItem::matchedCount).reversed())
                .thenComparingInt(IngredientMatchItem::totalMinutes)
                .thenComparingLong(IngredientMatchItem::recipeId));
        if (matchedItems.size() > limit) {
            matchedItems = new ArrayList<>(matchedItems.subList(0, limit));
        }
        return new IngredientMatchResponse(inputs, scanned, matchedItems);
    }

    private List<String> distinct(List<String> values) {
        Set<String> result = new LinkedHashSet<>();
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    result.add(value.trim());
                }
            }
        }
        return new ArrayList<>(result);
    }

    private List<String> cleanList(List<String> values) {
        List<String> result = new ArrayList<>();
        if (values == null) {
            return result;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                result.add(value.trim());
            }
        }
        return result;
    }

    private String coreText(RecipeDetail detail) {
        StringBuilder sb = new StringBuilder();
        append(sb, detail.title());
        append(sb, detail.summary());
        for (IngredientView item : detail.ingredients()) {
            append(sb, item.name());
            append(sb, item.note());
            append(sb, item.unit());
        }
        for (StepView step : detail.steps()) {
            append(sb, step.action());
        }
        return sb.toString();
    }

    private void append(StringBuilder sb, String value) {
        if (value != null && !value.isBlank()) {
            sb.append(value).append('\n');
        }
    }
}
