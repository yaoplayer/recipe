package com.recipeai.dto.eval;

/** 评测页概览：当前是否可跑真实模型 + 两种方式各自最近一次评测结果。 */
public record EvalOverview(
        boolean realAvailable,
        String configuredModel,
        boolean mockAvailable,
        EvalReport mockLatest,
        EvalReport realLatest
) {
}
