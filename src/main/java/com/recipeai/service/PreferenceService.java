package com.recipeai.service;

import com.recipeai.common.RecipeUtils;
import com.recipeai.domain.UserPreference;
import com.recipeai.dto.preference.PreferenceRequest;
import com.recipeai.dto.preference.PreferenceView;
import com.recipeai.mapper.PreferenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 饮食偏好档案：保存最近一次写菜谱使用的口味、份数、热量/时长上限、饮食限制与忌口，
 * 下次进入“写菜谱”时自动带入，避免重复填写。
 */
@Service
@RequiredArgsConstructor
public class PreferenceService {

    private final PreferenceMapper preferenceMapper;

    public PreferenceView get(Long userId) {
        UserPreference preference = preferenceMapper.findByUserId(userId);
        return preference == null ? null : toView(preference);
    }

    public PreferenceView save(Long userId, PreferenceRequest request) {
        UserPreference preference = new UserPreference();
        preference.setUserId(userId);
        preference.setCuisine(clean(request.cuisine()));
        preference.setTaste(clean(request.taste()));
        preference.setDifficulty(clean(request.difficulty()));
        preference.setMealType(clean(request.mealType()));
        preference.setServings(request.servings() == null ? 2 : Math.max(1, Math.min(12, request.servings())));
        preference.setMaxCalories(request.maxCalories());
        preference.setMaxMinutes(request.maxMinutes());
        preference.setDietary(joinList(request.dietary(), 8));
        preference.setAvoid(joinList(request.avoid(), 12));
        preference.setExtra(clean(request.extra()));
        preference.setUpdatedAt(LocalDateTime.now());
        if (preferenceMapper.update(preference) == 0) {
            try {
                preferenceMapper.insert(preference);
            } catch (DuplicateKeyException e) {
                preferenceMapper.update(preference);
            }
        }
        return toView(preference);
    }

    private PreferenceView toView(UserPreference preference) {
        return new PreferenceView(preference.getCuisine(), preference.getTaste(), preference.getDifficulty(),
                preference.getMealType(), preference.getServings(), preference.getMaxCalories(),
                preference.getMaxMinutes(), RecipeUtils.splitTags(preference.getDietary()),
                RecipeUtils.splitTags(preference.getAvoid()), preference.getExtra(), preference.getUpdatedAt());
    }

    private String clean(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > 30 ? trimmed.substring(0, 30) : trimmed;
    }

    private String joinList(List<String> values, int maxItems) {
        if (values == null) {
            return "";
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String item = value.trim().replace(",", "").replace("，", "");
            if (!item.isEmpty()) {
                cleaned.add(item.length() > 20 ? item.substring(0, 20) : item);
            }
            if (cleaned.size() >= maxItems) {
                break;
            }
        }
        return String.join(",", new ArrayList<>(cleaned));
    }
}
