package com.recipeai.service;

import com.recipeai.common.IngredientNutritionTable;
import com.recipeai.dto.recipe.IngredientView;
import com.recipeai.dto.recipe.NutritionAudit;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 营养交叉核算：不依赖大模型，用本地食材成分表按用量独立估算每份热量，
 * 与菜谱（通常由大模型生成）标注的热量比对，给出“一致 / 偏差较大 / 样本不足”三档结论。
 *
 * <p>这是软校验：不阻断生成流程，只作为可信度提示展示给用户。</p>
 */
@Service
public class NutritionAuditService {

    /** 可折算用量的食材占比低于该阈值时，认为样本不足，不下结论。 */
    private static final int MIN_COVERAGE_PERCENT = 55;
    /** 偏差在 30% 以内视为一致。 */
    private static final int TOLERANCE_PERCENT = 30;

    public NutritionAudit audit(List<IngredientView> ingredients, int servings, Integer reportedCalories) {
        if (ingredients == null || ingredients.isEmpty()) {
            return new NutritionAudit(NutritionAudit.UNVERIFIED, null, reportedCalories, null, 0,
                    "没有食材用量信息，暂无法独立核算。");
        }
        int total = ingredients.size();
        int counted = 0;
        double kcal = 0;
        double protein = 0;
        double fat = 0;
        double carbs = 0;
        for (IngredientView item : ingredients) {
            if (item == null) {
                continue;
            }
            IngredientNutritionTable.Food food = IngredientNutritionTable.find(item.name());
            if (food == null) {
                continue;
            }
            Double grams = IngredientNutritionTable.gramsOf(food, item.amount(), item.unit());
            if (grams == null || grams <= 0) {
                continue;
            }
            counted++;
            double factor = grams / 100.0;
            kcal += food.kcalPer100g() * factor;
            protein += food.proteinPer100g() * factor;
            fat += food.fatPer100g() * factor;
            carbs += food.carbsPer100g() * factor;
        }
        int coverage = (int) Math.round(counted * 100.0 / total);
        int safeServings = Math.max(1, servings);
        int estimated = (int) Math.round(kcal / safeServings);

        if (counted == 0 || estimated < 40) {
            return new NutritionAudit(NutritionAudit.UNVERIFIED, null, reportedCalories, null, coverage,
                    "食材用量多为“适量”或无法换算，暂无法独立核算，请以实际用量为准。");
        }
        if (coverage < MIN_COVERAGE_PERCENT) {
            return new NutritionAudit(NutritionAudit.UNVERIFIED, estimated, reportedCalories, null, coverage,
                    "仅 " + coverage + "% 的食材可折算用量，独立核算参考约 " + estimated
                            + " kcal/份，样本不足未作偏差判断。");
        }
        if (reportedCalories == null || reportedCalories <= 0) {
            return new NutritionAudit(NutritionAudit.UNVERIFIED, estimated, reportedCalories, null, coverage,
                    "菜谱未标注热量，按食材独立核算约 " + estimated + " kcal/份。");
        }
        int deviation = (int) Math.round(Math.abs(reportedCalories - estimated) * 100.0 / estimated);
        if (deviation <= TOLERANCE_PERCENT) {
            return new NutritionAudit(NutritionAudit.CONSISTENT, estimated, reportedCalories, deviation, coverage,
                    "独立核算约 " + estimated + " kcal/份，与标注值偏差 " + deviation + "%，在合理范围内"
                            + "（已覆盖 " + coverage + "% 的食材用量）。");
        }
        return new NutritionAudit(NutritionAudit.DEVIATION, estimated, reportedCalories, deviation, coverage,
                "独立核算约 " + estimated + " kcal/份，与标注值偏差 " + deviation + "%，建议核对食材用量或营养估算"
                        + "（核算按配料全部用量计入，未扣除煎炸余油）。");
    }
}
