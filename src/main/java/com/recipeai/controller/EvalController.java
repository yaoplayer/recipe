package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.dto.eval.EvalOverview;
import com.recipeai.dto.eval.EvalReport;
import com.recipeai.service.EvalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/eval")
@RequiredArgsConstructor
public class EvalController {

    private final EvalService evalService;

    @GetMapping("/latest")
    public ApiResponse<EvalOverview> latest() {
        return ApiResponse.ok(evalService.latest());
    }

    @GetMapping("/history")
    public ApiResponse<List<com.recipeai.dto.eval.EvalTrendPoint>> history() {
        return ApiResponse.ok(evalService.history());
    }

    @PostMapping("/run")
    public ApiResponse<List<EvalReport>> run(@RequestParam(defaultValue = "both") String provider) {
        return ApiResponse.ok(evalService.run(provider));
    }
}
