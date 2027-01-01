package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.service.TranslationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 动态内容双向翻译：按语言方向返回菜谱标题/简介的译文映射。
 * lang=en 返回「中文原文 → 英文」（供英文界面）；lang=zh 返回「英文原文 → 中文」（英文模式下生成的菜谱，切回中文界面用）。
 * 前端拉取后注入 i18n 词典，MutationObserver 会自动替换页面文本。
 */
@RestController
@RequestMapping("/api/i18n")
@RequiredArgsConstructor
public class TranslationController {

    private final TranslationService translationService;

    @GetMapping("/content")
    public ApiResponse<Map<String, String>> content(@RequestParam(defaultValue = "en") String lang) {
        return ApiResponse.ok("zh".equalsIgnoreCase(lang)
                ? translationService.recipeContentZh()
                : translationService.recipeContentEn());
    }
}
