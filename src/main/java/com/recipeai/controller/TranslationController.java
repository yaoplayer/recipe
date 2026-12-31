package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.service.TranslationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 动态内容翻译：英文界面按需获取菜谱标题/简介的英文映射，
 * 前端拉取后注入 i18n 词典，MutationObserver 会自动替换页面文本。
 */
@RestController
@RequestMapping("/api/i18n")
@RequiredArgsConstructor
public class TranslationController {

    private final TranslationService translationService;

    @GetMapping("/content")
    public ApiResponse<Map<String, String>> content() {
        return ApiResponse.ok(translationService.recipeContentEn());
    }
}
