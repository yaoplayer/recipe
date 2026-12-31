package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.dto.prompt.PromptUpdateRequest;
import com.recipeai.dto.prompt.PromptView;
import com.recipeai.service.PromptService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/prompt")
@RequiredArgsConstructor
public class AdminPromptController {

    private final PromptService promptService;

    @GetMapping
    public ApiResponse<PromptView> get() {
        return ApiResponse.ok(promptService.getView());
    }

    @PutMapping
    public ApiResponse<PromptView> update(@Valid @RequestBody PromptUpdateRequest request) {
        return ApiResponse.ok(promptService.update(request));
    }

    @PostMapping("/reset")
    public ApiResponse<PromptView> reset() {
        return ApiResponse.ok(promptService.reset());
    }
}
