package com.recipeai.dto.recipe;

/**
 * 营养交叉核算结果：用本地食材成分表独立估算一份菜的热量，再与菜谱标注值比对。
 *
 * <p>status：CONSISTENT（一致）/ DEVIATION（偏差较大）/ UNVERIFIED（可核算样本不足）。</p>
 */
public record NutritionAudit(
        String status,
        Integer estimatedCalories,
        Integer reportedCalories,
        Integer deviationPercent,
        Integer coveragePercent,
        String message
) {
    public static final String CONSISTENT = "CONSISTENT";
    public static final String DEVIATION = "DEVIATION";
    public static final String UNVERIFIED = "UNVERIFIED";
}
