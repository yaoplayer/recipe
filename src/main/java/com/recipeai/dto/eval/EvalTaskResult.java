package com.recipeai.dto.eval;

/** 评测中单条任务的执行结果。 */
public record EvalTaskResult(
        String idea,
        boolean success,
        boolean firstPass,
        int attempts,
        long latencyMs,
        int promptTokens,
        int completionTokens,
        Integer calories,
        String auditStatus,
        String error
) {
}
