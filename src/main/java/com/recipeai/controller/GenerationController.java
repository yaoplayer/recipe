package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.common.PageResult;
import com.recipeai.common.UserContext;
import com.recipeai.dto.generation.GenerationOutcome;
import com.recipeai.dto.generation.GenerationRecordView;
import com.recipeai.dto.generation.GenerationRequest;
import com.recipeai.service.GenerationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/generations")
@RequiredArgsConstructor
public class GenerationController {

    private final GenerationService generationService;

    @PostMapping
    public ApiResponse<GenerationOutcome> generate(@Valid @RequestBody GenerationRequest request) {
        // 游客（userId 为 null）走预览模式：调用大模型但结果不落库。
        return ApiResponse.ok(generationService.generate(UserContext.currentUserIdOrNull(), request));
    }

    @GetMapping
    public ApiResponse<PageResult<GenerationRecordView>> history(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(generationService.listRecords(UserContext.currentUser().getId(), page, size));
    }
}
