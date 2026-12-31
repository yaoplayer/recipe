package com.recipeai.dto.eval;

import java.time.LocalDateTime;

/** 评测趋势图数据点：一次历史评测的汇总指标。 */
public record EvalTrendPoint(
        Long id,
        String provider,
        String model,
        double passRate,
        double firstPassRate,
        double avgAttempts,
        long avgLatencyMs,
        int totalTokens,
        int deviationCount,
        LocalDateTime createdAt
) {
}
