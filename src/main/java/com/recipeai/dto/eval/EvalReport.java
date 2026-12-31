package com.recipeai.dto.eval;

import java.time.LocalDateTime;
import java.util.List;

/** 一轮模型评测的汇总报告。 */
public record EvalReport(
        String provider,
        String model,
        int total,
        int passed,
        int firstPass,
        double passRate,
        double firstPassRate,
        double avgAttempts,
        long avgLatencyMs,
        int promptTokens,
        int completionTokens,
        int deviationCount,
        LocalDateTime createdAt,
        List<EvalTaskResult> tasks
) {
}
