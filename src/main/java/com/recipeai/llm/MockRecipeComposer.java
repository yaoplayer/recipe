package com.recipeai.llm;

import com.recipeai.common.RecipeUtils;
import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedNutrition;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GeneratedStep;
import com.recipeai.dto.generation.GenerationRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 离线演示模式下的“模拟大模型”：按关键词、饮食约束、时长与热量限制，
 * 从 {@link MockRecipeLibrary} 中挑出最贴近用户需求的一道菜，并按人数缩放用量。
 *
 * <p>它只用于没有 API Key 的演示/测试环境，不等同于真实的大模型推理；
 * 系统仍会把它输出的 JSON 交给与真实模型完全相同的解析、校验和入库流水线。</p>
 */
@Component
public class MockRecipeComposer {

    private final List<MockRecipeLibrary.Blueprint> blueprints = MockRecipeLibrary.blueprints();

    public GeneratedRecipe compose(GenerationRequest request) {
        GenerationRequest req = request == null ? defaultRequest() : request;
        List<String> dietary = req.dietary() == null ? List.of() : req.dietary();
        List<String> avoid = req.avoid() == null ? List.of() : req.avoid();
        int servings = req.servings() == null ? 2 : req.servings();
        String idea = req.idea() == null ? "" : req.idea().trim();
        List<String> userIngredients = req.ingredients() == null ? List.of() : req.ingredients();

        List<Candidate> candidates = new ArrayList<>();
        for (MockRecipeLibrary.Blueprint blueprint : blueprints) {
            GeneratedRecipe recipe = blueprint.recipe();
            String text = RecipeValidator.coreText(recipe);
            if (!DietaryRules.isCompatible(text, dietary, avoid)) {
                continue;
            }
            if (req.maxCalories() != null && recipe.nutrition().caloriesPerServing() > req.maxCalories()) {
                continue;
            }
            if (req.maxMinutes() != null && recipe.prepMinutes() + recipe.cookMinutes() > req.maxMinutes()) {
                continue;
            }
            candidates.add(new Candidate(recipe, score(blueprint, recipe, req, idea, userIngredients)));
        }

        boolean cuisineRequested = req.cuisine() != null && !req.cuisine().isBlank()
                && !"不限".equals(req.cuisine().trim()) && !"随机".equals(req.cuisine().trim())
                && !"其他".equals(req.cuisine().trim());
        if (cuisineRequested) {
            List<Candidate> byCuisine = new ArrayList<>();
            for (Candidate candidate : candidates) {
                if (candidate.recipe.cuisine() != null && candidate.recipe.cuisine().contains(req.cuisine().trim())) {
                    byCuisine.add(candidate);
                }
            }
            if (!byCuisine.isEmpty()) {
                candidates = byCuisine;
            }
        }

        if (candidates.isEmpty()) {
            return composeFallback(req, dietary, avoid);
        }

        candidates.sort(Comparator.comparingInt(Candidate::score).reversed()
                .thenComparing(candidate -> candidate.recipe.title()));
        GeneratedRecipe chosen = candidates.get(0).recipe;
        String difficulty = RecipeUtils.isDifficultySpecified(req.difficulty())
                ? RecipeUtils.normalizeDifficulty(req.difficulty()) : chosen.difficulty();
        String summary = chosen.summary();
        if (!dietary.isEmpty() || !avoid.isEmpty()) {
            summary = summary + " 已按你的饮食限制与忌口调整。";
        }
        if (summary.length() > 240) {
            summary = summary.substring(0, 240);
        }
        return scale(chosen, servings, difficulty, summary);
    }

    private int score(MockRecipeLibrary.Blueprint blueprint, GeneratedRecipe recipe, GenerationRequest req,
                      String idea, List<String> userIngredients) {
        int score = 0;
        String lowerIdea = idea.toLowerCase();
        for (String keyword : blueprint.keywords()) {
            if (keyword == null || keyword.isBlank()) {
                continue;
            }
            String key = keyword.toLowerCase();
            if (lowerIdea.contains(key)) {
                score = Math.max(score, 100 + Math.min(30, key.length() * 3));
            }
        }
        String text = RecipeValidator.coreText(recipe).toLowerCase();
        for (String ingredient : userIngredients) {
            if (ingredient == null) {
                continue;
            }
            String value = ingredient.trim().toLowerCase();
            if (!value.isEmpty() && text.contains(value)) {
                score += 12;
            }
        }
        if (req.mealType() != null && !req.mealType().isBlank()) {
            String meal = req.mealType().trim();
            if (text.contains(meal.toLowerCase()) || recipe.tags().stream().anyMatch(tag -> tag.contains(meal))) {
                score += 20;
            }
        }
        if (req.taste() != null && !req.taste().isBlank()) {
            String taste = req.taste().trim().toLowerCase();
            if (text.contains(taste) || recipe.tags().stream().anyMatch(tag -> tag.contains(taste))) {
                score += 8;
            }
        }
        if (req.cuisine() != null && !req.cuisine().isBlank()
                && recipe.cuisine() != null && recipe.cuisine().contains(req.cuisine().trim())) {
            score += 30;
        }
        return score;
    }

    private GeneratedRecipe scale(GeneratedRecipe base, int targetServings, String difficulty, String summary) {
        int baseServings = base.servings() == null || base.servings() <= 0 ? 2 : base.servings();
        BigDecimal ratio = BigDecimal.valueOf(targetServings)
                .divide(BigDecimal.valueOf(baseServings), 6, RoundingMode.HALF_UP);
        List<GeneratedIngredient> ingredients = new ArrayList<>();
        if (base.ingredients() != null) {
            for (GeneratedIngredient item : base.ingredients()) {
                BigDecimal amount = item.amount();
                if (amount != null) {
                    BigDecimal scaled = amount.multiply(ratio).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
                    if (scaled.scale() < 0) {
                        scaled = scaled.setScale(0, RoundingMode.HALF_UP);
                    }
                    amount = scaled;
                }
                ingredients.add(new GeneratedIngredient(item.name(), amount, item.unit(), item.note()));
            }
        }
        return new GeneratedRecipe(base.title(), summary, base.cuisine(), difficulty,
                base.prepMinutes(), base.cookMinutes(), targetServings, base.tags(), ingredients,
                base.steps(), base.tips(), base.nutrition());
    }

    /** 当知识库里没有满足约束的示例菜谱时，按允许的食材拼出一个保守的家常做法。 */
    private GeneratedRecipe composeFallback(GenerationRequest req, List<String> dietary, List<String> avoid) {
        int servings = req.servings() == null ? 2 : req.servings();
        int total = req.maxMinutes() == null ? 15 : req.maxMinutes();
        int prep = Math.min(5, Math.max(1, total / 3));
        int cook = Math.max(1, total - prep);
        boolean plantPreferred = containsAny(dietary, "素食", "纯素", "全素", "蛋奶素");

        List<String> proteinPool = plantPreferred
                ? List.of("北豆腐", "鹰嘴豆", "毛豆", "鸡蛋")
                : List.of("鸡蛋", "鸡胸肉", "虾仁", "北豆腐", "牛肉");
        String protein = firstAllowed(proteinPool, dietary, avoid);
        List<String> vegPool = List.of("西兰花", "胡萝卜", "土豆", "番茄", "黄瓜", "香菇", "南瓜", "青椒", "茄子", "玉米");
        List<String> veggies = new ArrayList<>();
        for (String veg : vegPool) {
            if (!veg.equals(protein) && isAllowed(veg, dietary, avoid)) {
                veggies.add(veg);
            }
            if (veggies.size() == 2) {
                break;
            }
        }
        if (protein == null && !veggies.isEmpty()) {
            protein = veggies.remove(0);
        }
        if (protein == null || veggies.isEmpty()) {
            // 忌口过多导致没有可用食材，直接返回一个无法通过校验的占位结果，由校验器给出明确错误。
            protein = "时令蔬菜";
        }

        boolean oilAllowed = isAllowed("食用油", dietary, avoid);
        boolean saltAllowed = isAllowed("盐", dietary, avoid);
        boolean garlicAllowed = isAllowed("蒜", dietary, avoid);

        List<GeneratedIngredient> ingredients = new ArrayList<>();
        addIngredient(ingredients, proteinSpec(protein));
        for (String veg : veggies) {
            addIngredient(ingredients, vegSpec(veg));
        }
        if (garlicAllowed) {
            addIngredient(ingredients, "蒜|2|瓣|切末");
        }
        if (oilAllowed) {
            addIngredient(ingredients, "食用油|10|ml|");
        }
        if (saltAllowed) {
            addIngredient(ingredients, "盐|2|g|");
        }

        String vegText = String.join("、", veggies);
        String second = "热锅" + (oilAllowed ? "倒少许油，" : "")
                + "先下" + protein + "翻炒至断生或表面微黄，再加入" + (vegText.isEmpty() ? "配菜" : vegText) + "一起翻炒。";
        String third = (saltAllowed ? "加盐调味，继续翻炒" : "按自己的口味简单调味，继续翻炒")
                + "至食材熟透，保持蔬菜脆嫩即可出锅。";
        List<GeneratedStep> steps = List.of(
                new GeneratedStep("将" + (vegText.isEmpty() ? "配菜" : vegText) + "洗净切成适口大小，"
                        + prepText(protein) + "备用。", 4),
                new GeneratedStep(second, 4),
                new GeneratedStep(third, 3)
        );

        String title = fallbackTitle(protein);
        boolean highProtein = List.of("鸡蛋", "鸡胸肉", "虾仁", "牛肉", "北豆腐", "毛豆").contains(protein);
        List<String> tags = new ArrayList<>(List.of("家常菜", "快手菜"));
        if (highProtein) {
            tags.add("高蛋白");
        }
        if (plantPreferred) {
            tags.add("素食");
        }
        boolean lighter = plantPreferred || protein.equals("鸡胸肉") || protein.equals("虾仁");
        int defaultCalories = lighter ? 190 : 260;
        int calories = req.maxCalories() == null ? defaultCalories : Math.min(defaultCalories, req.maxCalories());
        GeneratedNutrition nutrition = lighter
                ? new GeneratedNutrition(calories, BigDecimal.valueOf(10), BigDecimal.valueOf(7), BigDecimal.valueOf(20))
                : new GeneratedNutrition(calories, BigDecimal.valueOf(24), BigDecimal.valueOf(13), BigDecimal.valueOf(18));
        String difficulty = RecipeUtils.isDifficultySpecified(req.difficulty())
                ? RecipeUtils.normalizeDifficulty(req.difficulty()) : "简单";
        return new GeneratedRecipe(title,
                "根据你的饮食限制与忌口要求定制的家常菜，食材简单、步骤清晰，适合作为日常快手餐。",
                "家常菜", difficulty, prep, cook, servings, tags, ingredients, steps,
                List.of("蔬菜下锅后保持中大火快炒，口感更脆嫩。"), nutrition);
    }

    private String firstAllowed(List<String> pool, List<String> dietary, List<String> avoid) {
        for (String item : pool) {
            if (isAllowed(item, dietary, avoid)) {
                return item;
            }
        }
        return null;
    }

    private boolean isAllowed(String item, List<String> dietary, List<String> avoid) {
        return DietaryRules.isCompatible(item, dietary, avoid);
    }

    private boolean containsAny(List<String> values, String... keywords) {
        for (String value : values) {
            if (value == null) {
                continue;
            }
            for (String keyword : keywords) {
                if (value.contains(keyword)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void addIngredient(List<GeneratedIngredient> list, String spec) {
        String[] parts = spec.split("\\|", -1);
        BigDecimal amount = parts[1].isBlank() ? null : new BigDecimal(parts[1]);
        String unit = parts[2].isBlank() ? null : parts[2];
        String note = parts.length > 3 && !parts[3].isBlank() ? parts[3] : null;
        list.add(new GeneratedIngredient(parts[0], amount, unit, note));
    }

    private String proteinSpec(String protein) {
        return switch (protein) {
            case "鸡蛋" -> "鸡蛋|3|个|打入碗中搅散";
            case "鸡胸肉" -> "鸡胸肉|200|g|切成薄片";
            case "虾仁" -> "虾仁|200|g|去虾线擦干";
            case "北豆腐" -> "北豆腐|300|g|切成小块";
            case "牛肉" -> "牛肉|200|g|切成薄片";
            case "鹰嘴豆" -> "熟鹰嘴豆|150|g|沥干";
            case "毛豆" -> "毛豆仁|150|g|洗净";
            default -> protein + "|200|g|切成适口大小";
        };
    }

    private String vegSpec(String veg) {
        return switch (veg) {
            case "西兰花" -> "西兰花|300|g|掰小朵";
            case "胡萝卜" -> "胡萝卜|1|根|切片";
            case "土豆" -> "土豆|2|个|切块";
            case "番茄" -> "番茄|2|个|切块";
            case "黄瓜" -> "黄瓜|2|根|切片";
            case "香菇" -> "鲜香菇|150|g|切片";
            case "南瓜" -> "南瓜|300|g|切块";
            case "青椒" -> "青椒|2|个|切块";
            case "茄子" -> "茄子|2|根|切块";
            case "玉米" -> "玉米|2|根|切段";
            default -> veg + "|200|g|切成适口大小";
        };
    }

    private String prepText(String protein) {
        return switch (protein) {
            case "鸡蛋" -> "鸡蛋打入碗中搅散";
            case "北豆腐", "鹰嘴豆", "毛豆仁", "毛豆" -> protein + "沥干水分";
            default -> protein + "切成适口大小";
        };
    }

    private String fallbackTitle(String protein) {
        return switch (protein) {
            case "鸡蛋" -> "时蔬炒蛋";
            case "鸡胸肉" -> "时蔬鸡胸小炒";
            case "虾仁" -> "时蔬炒虾仁";
            case "牛肉" -> "时蔬牛肉小炒";
            case "北豆腐" -> "家常烧豆腐";
            case "鹰嘴豆" -> "时蔬鹰嘴豆";
            case "毛豆" -> "时蔬炒毛豆";
            default -> "家常时蔬小炒";
        };
    }

    private GenerationRequest defaultRequest() {
        return new GenerationRequest("家常快手菜", List.of(), "家常菜", "清淡", "简单", 2,
                null, null, "午餐", List.of(), List.of(), null, "zh");
    }

    private record Candidate(GeneratedRecipe recipe, int score) {
    }
}
