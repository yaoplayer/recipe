package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.common.UserContext;
import com.recipeai.service.WeeklyReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 一周饮食周报：本周 AI 菜谱营养汇总与大模型生成的均衡度报告。 */
@RestController
@RequestMapping("/api/stats/weekly-report")
@RequiredArgsConstructor
public class WeeklyReportController {

    private final WeeklyReportService weeklyReportService;

    @GetMapping
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(weeklyReportService.overview(UserContext.currentUser().getId()));
    }

    @PostMapping("/generate")
    public ApiResponse<String> generate() {
        return ApiResponse.ok(weeklyReportService.generate(UserContext.currentUser().getId()));
    }
}
