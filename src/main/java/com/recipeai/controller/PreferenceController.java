package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.common.UserContext;
import com.recipeai.dto.preference.PreferenceRequest;
import com.recipeai.dto.preference.PreferenceView;
import com.recipeai.service.PreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/preferences")
@RequiredArgsConstructor
public class PreferenceController {

    private final PreferenceService preferenceService;

    @GetMapping
    public ApiResponse<PreferenceView> get() {
        return ApiResponse.ok(preferenceService.get(UserContext.currentUser().getId()));
    }

    @PutMapping
    public ApiResponse<PreferenceView> save(@Valid @RequestBody PreferenceRequest request) {
        return ApiResponse.ok(preferenceService.save(UserContext.currentUser().getId(), request));
    }
}
