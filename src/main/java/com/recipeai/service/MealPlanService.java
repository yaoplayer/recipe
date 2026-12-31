package com.recipeai.service;

import com.recipeai.common.BusinessException;
import com.recipeai.common.IngredientCategory;
import com.recipeai.common.RecipeUtils;
import com.recipeai.domain.MealPlan;
import com.recipeai.domain.MealPlanItem;
import com.recipeai.domain.Recipe;
import com.recipeai.domain.RecipeIngredient;
import com.recipeai.domain.ShoppingCheck;
import com.recipeai.dto.plan.MealPlanDetail;
import com.recipeai.dto.plan.MealPlanRequest;
import com.recipeai.dto.plan.MealPlanSummary;
import com.recipeai.dto.plan.PlanDay;
import com.recipeai.dto.plan.PlanMeal;
import com.recipeai.dto.plan.ShoppingCategory;
import com.recipeai.dto.plan.ShoppingItem;
import com.recipeai.dto.plan.ShoppingList;
import com.recipeai.dto.recipe.IngredientView;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.dto.recipe.StepView;
import com.recipeai.llm.DietaryRules;
import com.recipeai.mapper.IngredientMapper;
import com.recipeai.mapper.MealPlanItemMapper;
import com.recipeai.mapper.MealPlanMapper;
import com.recipeai.mapper.RecipeMapper;
import com.recipeai.mapper.ShoppingCheckMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 一周餐单与购物清单。
 *
 * <p>餐单编排完全在本地完成（不消耗大模型 Token）：先从菜谱库过滤掉不符合饮食限制/忌口/菜系的菜谱，
 * 再按“餐次合适度 + 热量接近时段预算 + 减少重复 + 菜系偏好”打分，为每天的早/午/晚餐各挑一道菜。
 * 购物清单按人份放大食材用量，同名同单位的食材合并数量并分类，勾选状态写入 shopping_check 表。</p>
 */
@Service
@RequiredArgsConstructor
public class MealPlanService {

    private static final List<String> MEAL_TYPES = List.of("早餐", "午餐", "晚餐");
    private static final double[] MEAL_SHARE = {0.25, 0.40, 0.35};
    private static final int[] DEFAULT_BUDGET = {350, 650, 600};
    private static final int DEFAULT_DAILY_CALORIES = 1800;

    private final MealPlanMapper planMapper;
    private final MealPlanItemMapper itemMapper;
    private final ShoppingCheckMapper checkMapper;
    private final RecipeMapper recipeMapper;
    private final IngredientMapper ingredientMapper;
    private final RecipeService recipeService;

    public List<MealPlanSummary> listPlans(Long userId) {
        List<MealPlanSummary> result = new ArrayList<>();
        for (MealPlan plan : planMapper.findByUser(userId, 50)) {
            result.add(toSummary(plan));
        }
        return result;
    }

    @Transactional
    public MealPlanDetail createPlan(Long userId, MealPlanRequest request) {
        int days = request.days() == null ? 7 : request.days();
        int servings = request.servings() == null ? 2 : request.servings();
        LocalDate startDate = request.startDate() == null ? LocalDate.now() : request.startDate();
        String cuisine = clean(request.cuisine());
        if ("不限".equals(cuisine) || "随机".equals(cuisine)) {
            cuisine = null;
        }
        List<String> dietary = cleanList(request.dietary());
        List<String> avoid = cleanList(request.avoid());
        Integer targetCalories = request.targetCalories();

        List<RecipeDetail> all = recipeService.listAllDetails(userId);
        List<RecipeDetail> pool = new ArrayList<>();
        for (RecipeDetail detail : all) {
            if (dietary.isEmpty() && avoid.isEmpty()) {
                pool.add(detail);
                continue;
            }
            if (DietaryRules.isCompatible(coreText(detail), dietary, avoid)) {
                pool.add(detail);
            }
        }
        if (pool.isEmpty()) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "菜谱库里还没有满足这些饮食限制与忌口的菜谱，请放宽条件或先去写几道菜。");
        }
        pool.sort(Comparator.comparing(RecipeDetail::id));

        int dailyTarget = targetCalories == null ? DEFAULT_DAILY_CALORIES : targetCalories;
        Map<Long, Integer> usedCount = new HashMap<>();
        Map<Long, Integer> lastUsedDay = new HashMap<>();
        List<MealPlanItem> items = new ArrayList<>();

        for (int day = 1; day <= days; day++) {
            Set<Long> usedToday = new HashSet<>();
            Set<String> usedTitlesToday = new HashSet<>();
            LocalDate date = startDate.plusDays(day - 1);
            for (int slot = 0; slot < MEAL_TYPES.size(); slot++) {
                int budget = targetCalories == null
                        ? DEFAULT_BUDGET[slot]
                        : (int) Math.round(dailyTarget * MEAL_SHARE[slot]);
                RecipeDetail chosen = choose(pool, slot, budget, usedCount, lastUsedDay, day, cuisine,
                        usedToday, usedTitlesToday);
                if (chosen == null) {
                    continue;
                }
                usedToday.add(chosen.id());
                usedTitlesToday.add(chosen.title());
                usedCount.merge(chosen.id(), 1, Integer::sum);
                lastUsedDay.put(chosen.id(), day);
                MealPlanItem item = new MealPlanItem();
                item.setPlanId(null);
                item.setDayNo(day);
                item.setMealDate(date);
                item.setMealType(MEAL_TYPES.get(slot));
                item.setRecipeId(chosen.id());
                item.setServings(servings);
                item.setSortOrder(slot);
                items.add(item);
            }
        }

        MealPlan plan = new MealPlan();
        plan.setUserId(userId);
        plan.setName(resolveName(request.name(), startDate, days));
        plan.setStartDate(startDate);
        plan.setDays(days);
        plan.setServings(servings);
        plan.setTargetCalories(targetCalories);
        plan.setCuisine(cuisine);
        plan.setDietary(RecipeUtils.joinTags(dietary));
        plan.setAvoid(RecipeUtils.joinTags(avoid));
        plan.setCreatedAt(LocalDateTime.now());
        planMapper.insert(plan);
        for (MealPlanItem item : items) {
            item.setPlanId(plan.getId());
        }
        if (!items.isEmpty()) {
            itemMapper.insertBatch(items);
        }
        return buildDetail(plan);
    }

    public MealPlanDetail getPlan(Long userId, Long planId) {
        MealPlan plan = requireOwned(planId, userId);
        return buildDetail(plan);
    }

    /**
     * 单餐替换：保留饮食限制、忌口与热量预算，在“本周未用过”的菜谱里挑分数最高的一道替换指定餐次，
     * 同一餐次与同一天其它餐次不会出现重复菜谱。
     */
    @Transactional
    public MealPlanDetail replaceMeal(Long userId, Long planId, int dayNo, String mealType) {
        MealPlan plan = requireOwned(planId, userId);
        if (dayNo < 1 || dayNo > RecipeUtils.nvl(plan.getDays(), 0)) {
            throw new BusinessException("餐单天数不正确");
        }
        int slot = MEAL_TYPES.indexOf(mealType);
        if (slot < 0) {
            throw new BusinessException("餐次只能是早餐、午餐或晚餐");
        }
        List<MealPlanItem> items = itemMapper.findByPlanId(planId);
        MealPlanItem target = null;
        for (MealPlanItem item : items) {
            if (item.getDayNo() != null && item.getDayNo() == dayNo && mealType.equals(item.getMealType())) {
                target = item;
                break;
            }
        }
        if (target == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "这顿饭还没有安排菜谱");
        }

        List<String> dietary = RecipeUtils.splitTags(plan.getDietary());
        List<String> avoid = RecipeUtils.splitTags(plan.getAvoid());
        List<RecipeDetail> pool = new ArrayList<>();
        for (RecipeDetail detail : recipeService.listAllDetails(userId)) {
            if (detail.id().equals(target.getRecipeId())) {
                continue;
            }
            if (DietaryRules.isCompatible(coreText(detail), dietary, avoid)) {
                pool.add(detail);
            }
        }
        if (pool.isEmpty()) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "菜谱库里暂时没有其他满足条件的菜谱可以替换，先去写几道新菜吧。");
        }

        Set<Long> usedToday = new HashSet<>();
        Set<Long> usedInPlan = new HashSet<>();
        Map<Long, Integer> usedCount = new HashMap<>();
        Map<Long, Integer> lastUsedDay = new HashMap<>();
        for (MealPlanItem item : items) {
            if (item == target) {
                continue;
            }
            usedInPlan.add(item.getRecipeId());
            if (item.getDayNo() != null && item.getDayNo() == dayNo) {
                usedToday.add(item.getRecipeId());
            }
            usedCount.merge(item.getRecipeId(), 1, Integer::sum);
            if (item.getDayNo() != null) {
                lastUsedDay.merge(item.getRecipeId(), item.getDayNo(), Math::max);
            }
        }
        // 优先选本周还没出现在餐单里的菜谱；若全部用过，再放宽到“只在今天不重复”
        List<RecipeDetail> candidates = new ArrayList<>();
        for (RecipeDetail detail : pool) {
            if (!usedInPlan.contains(detail.id())) {
                candidates.add(detail);
            }
        }
        if (candidates.isEmpty()) {
            candidates = pool;
        }
        int budget = plan.getTargetCalories() == null
                ? DEFAULT_BUDGET[slot]
                : (int) Math.round((double) plan.getTargetCalories() * MEAL_SHARE[slot]);
        RecipeDetail best = null;
        int bestScore = Integer.MIN_VALUE;
        for (RecipeDetail detail : candidates) {
            if (usedToday.contains(detail.id())) {
                continue;
            }
            int score = score(detail, slot, budget, usedCount, lastUsedDay, dayNo, plan.getCuisine());
            if (score > bestScore) {
                bestScore = score;
                best = detail;
            }
        }
        if (best == null) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "今天其余餐次已经用过可以替换的菜谱，先换另一顿试试。");
        }
        itemMapper.updateRecipe(target.getId(), best.id());
        return buildDetail(plan);
    }

    @Transactional
    public void deletePlan(Long userId, Long planId) {
        MealPlan plan = requireOwned(planId, userId);
        checkMapper.deleteByPlanId(planId);
        itemMapper.deleteByPlanId(planId);
        planMapper.deleteById(plan.getId());
    }

    public ShoppingList getShoppingList(Long userId, Long planId) {
        MealPlan plan = requireOwned(planId, userId);
        List<MealPlanItem> items = itemMapper.findByPlanId(planId);
        Map<String, Accumulator> aggregate = new LinkedHashMap<>();
        Map<Long, Recipe> recipeCache = new HashMap<>();

        for (MealPlanItem item : items) {
            Recipe recipe = recipeCache.computeIfAbsent(item.getRecipeId(), recipeMapper::findById);
            if (recipe == null) {
                continue;
            }
            int baseServings = recipe.getServings() == null || recipe.getServings() <= 0 ? 1 : recipe.getServings();
            BigDecimal ratio = BigDecimal.valueOf(item.getServings() == null ? 1 : item.getServings())
                    .divide(BigDecimal.valueOf(baseServings), 6, RoundingMode.HALF_UP);
            for (RecipeIngredient ingredient : ingredientMapper.findByRecipeId(recipe.getId())) {
                if (IngredientCategory.isWater(ingredient.getName())) {
                    continue;
                }
                String name = ingredient.getName().trim();
                String unit = IngredientCategory.normalizeUnit(ingredient.getUnit());
                BigDecimal amount = ingredient.getAmount();
                if (amount == null) {
                    unit = "适量";
                }
                String key = name + "|" + unit;
                Accumulator acc = aggregate.get(key);
                if (acc == null) {
                    acc = new Accumulator(name, unit, IngredientCategory.categoryOf(name));
                    aggregate.put(key, acc);
                }
                if (amount != null) {
                    BigDecimal scaled = amount.multiply(ratio).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
                    if (scaled.scale() < 0) {
                        scaled = scaled.setScale(0, RoundingMode.HALF_UP);
                    }
                    acc.amount = acc.amount == null ? scaled : acc.amount.add(scaled);
                }
                if (acc.recipes.size() < 4) {
                    acc.recipes.add(recipe.getTitle());
                }
            }
        }

        Map<String, Boolean> checked = new HashMap<>();
        for (ShoppingCheck check : checkMapper.findByPlanId(planId)) {
            checked.put(check.getItemKey(), check.getChecked() != null && check.getChecked() == 1);
        }

        Map<String, List<ShoppingItem>> grouped = new LinkedHashMap<>();
        for (String category : IngredientCategory.ORDER) {
            grouped.put(category, new ArrayList<>());
        }
        for (Map.Entry<String, Accumulator> entry : aggregate.entrySet()) {
            Accumulator acc = entry.getValue();
            boolean isChecked = checked.getOrDefault(entry.getKey(), false);
            ShoppingItem item = new ShoppingItem(entry.getKey(), acc.name, acc.amount, acc.unit,
                    acc.category, new ArrayList<>(acc.recipes), isChecked, IngredientCategory.isStaple(acc.name));
            grouped.computeIfAbsent(acc.category, k -> new ArrayList<>()).add(item);
        }
        List<ShoppingCategory> categories = new ArrayList<>();
        int total = 0;
        int checkedCount = 0;
        for (String category : IngredientCategory.ORDER) {
            List<ShoppingItem> list = grouped.getOrDefault(category, List.of());
            if (list.isEmpty()) {
                continue;
            }
            categories.add(new ShoppingCategory(category, list));
            total += list.size();
            for (ShoppingItem item : list) {
                if (item.checked()) {
                    checkedCount++;
                }
            }
        }
        return new ShoppingList(planId, plan.getName(), plan.getServings(), plan.getDays(),
                total, checkedCount, categories);
    }

    @Transactional
    public void setShoppingChecked(Long userId, Long planId, String key, boolean checked) {
        requireOwned(planId, userId);
        ShoppingList shoppingList = getShoppingList(userId, planId);
        boolean exists = false;
        for (ShoppingCategory category : shoppingList.categories()) {
            for (ShoppingItem item : category.items()) {
                if (item.key().equals(key)) {
                    exists = true;
                    break;
                }
            }
        }
        if (!exists) {
            throw new BusinessException("购物项不存在或已经变化，请刷新购物清单");
        }
        ShoppingCheck existing = checkMapper.findOne(planId, key);
        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            ShoppingCheck check = new ShoppingCheck();
            check.setPlanId(planId);
            check.setItemKey(key);
            check.setChecked(checked ? 1 : 0);
            check.setUpdatedAt(now);
            checkMapper.insert(check);
        } else {
            existing.setChecked(checked ? 1 : 0);
            existing.setUpdatedAt(now);
            checkMapper.update(existing);
        }
    }

    private RecipeDetail choose(List<RecipeDetail> pool, int slot, int budget,
                                Map<Long, Integer> usedCount, Map<Long, Integer> lastUsedDay,
                                int day, String cuisine, Set<Long> usedToday, Set<String> usedTitlesToday) {
        RecipeDetail best = null;
        int bestScore = Integer.MIN_VALUE;
        for (RecipeDetail detail : pool) {
            if (usedToday.contains(detail.id()) || usedTitlesToday.contains(detail.title())) {
                continue;
            }
            int score = score(detail, slot, budget, usedCount, lastUsedDay, day, cuisine);
            if (score > bestScore) {
                bestScore = score;
                best = detail;
            }
        }
        if (best == null) {
            // 可用菜谱比一天三餐还少时，允许同日重复，保证三天/一周仍能排满。
            for (RecipeDetail detail : pool) {
                if (usedTitlesToday.contains(detail.title())) {
                    continue;
                }
                int score = score(detail, slot, budget, usedCount, lastUsedDay, day, cuisine);
                if (score > bestScore) {
                    bestScore = score;
                    best = detail;
                }
            }
        }
        return best;
    }

    private int score(RecipeDetail detail, int slot, int budget, Map<Long, Integer> usedCount,
                      Map<Long, Integer> lastUsedDay, int day, String cuisine) {
        int score = 0;
        boolean breakfast = isBreakfast(detail);
        Integer calories = detail.caloriesPerServing();
        if (slot == 0) {
            score += breakfast ? 80 : -35;
            if (calories != null && calories <= 300 && detail.totalMinutes() <= 20) {
                score += 25;
            }
        } else {
            score += breakfast ? -60 : 25;
        }
        if (calories == null) {
            score -= 20;
        } else {
            score -= Math.min(90, Math.abs(calories - budget) / 6);
        }
        int used = usedCount.getOrDefault(detail.id(), 0);
        score -= Math.min(60, used * 18);
        Integer lastDay = lastUsedDay.get(detail.id());
        if (lastDay != null) {
            int gap = day - lastDay;
            if (gap <= 1) {
                score -= 30;
            } else if (gap == 2) {
                score -= 15;
            }
        }
        if (cuisine != null && cuisine.equals(detail.cuisine())) {
            score += 20;
        }
        return score;
    }

    private boolean isBreakfast(RecipeDetail detail) {
        if (detail.tags() != null) {
            for (String tag : detail.tags()) {
                if (tag.contains("早餐")) {
                    return true;
                }
            }
        }
        String title = detail.title() == null ? "" : detail.title();
        return title.contains("粥") || title.contains("三明治") || title.contains("酸奶杯")
                || title.contains("吐司") || title.contains("燕麦");
    }

    private MealPlanDetail buildDetail(MealPlan plan) {
        List<MealPlanItem> items = itemMapper.findByPlanId(plan.getId());
        Map<Long, Recipe> cache = new HashMap<>();
        List<PlanDay> days = new ArrayList<>();
        int totalMeals = 0;
        for (int dayNo = 1; dayNo <= plan.getDays(); dayNo++) {
            List<PlanMeal> meals = new ArrayList<>();
            int totalCalories = 0;
            BigDecimal totalProtein = BigDecimal.ZERO;
            BigDecimal totalFat = BigDecimal.ZERO;
            BigDecimal totalCarbs = BigDecimal.ZERO;
            for (MealPlanItem item : items) {
                if (item.getDayNo() == null || item.getDayNo() != dayNo) {
                    continue;
                }
                Recipe recipe = cache.computeIfAbsent(item.getRecipeId(), recipeMapper::findById);
                if (recipe == null) {
                    continue;
                }
                int calories = RecipeUtils.nvl(recipe.getCaloriesPerServing(), 0);
                totalCalories += calories;
                totalProtein = totalProtein.add(decimal(recipe.getProteinPerServing()));
                totalFat = totalFat.add(decimal(recipe.getFatPerServing()));
                totalCarbs = totalCarbs.add(decimal(recipe.getCarbsPerServing()));
                totalMeals++;
                meals.add(new PlanMeal(item.getMealType(), recipe.getId(), recipe.getTitle(),
                        recipe.getCuisine(), recipe.getDifficulty(), recipe.getCaloriesPerServing(),
                        RecipeUtils.nvl(recipe.getPrepMinutes(), 0) + RecipeUtils.nvl(recipe.getCookMinutes(), 0),
                        RecipeUtils.nvl(item.getServings(), plan.getServings()),
                        RecipeUtils.splitTags(recipe.getTags())));
            }
            days.add(new PlanDay(dayNo, plan.getStartDate().plusDays(dayNo - 1), totalCalories,
                    round1(totalProtein), round1(totalFat), round1(totalCarbs), meals));
        }
        return new MealPlanDetail(plan.getId(), plan.getName(), plan.getStartDate(),
                plan.getStartDate().plusDays(plan.getDays() - 1), plan.getDays(),
                RecipeUtils.nvl(plan.getServings(), 2), plan.getTargetCalories(), plan.getCuisine(),
                RecipeUtils.splitTags(plan.getDietary()), RecipeUtils.splitTags(plan.getAvoid()),
                plan.getCreatedAt(), totalMeals, days);
    }

    private MealPlanSummary toSummary(MealPlan plan) {
        int days = RecipeUtils.nvl(plan.getDays(), 1);
        return new MealPlanSummary(plan.getId(), plan.getName(), plan.getStartDate(),
                plan.getStartDate().plusDays(Math.max(0, days - 1)), days,
                RecipeUtils.nvl(plan.getServings(), 2), plan.getTargetCalories(), plan.getCreatedAt());
    }

    private MealPlan requireOwned(Long planId, Long userId) {
        MealPlan plan = planMapper.findById(planId);
        if (plan == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "餐单不存在或已经被删除");
        }
        if (userId == null || !userId.equals(plan.getUserId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只有餐单的作者可以查看或修改它");
        }
        return plan;
    }

    private String coreText(RecipeDetail detail) {
        StringBuilder sb = new StringBuilder();
        append(sb, detail.title());
        append(sb, detail.summary());
        for (IngredientView item : detail.ingredients()) {
            append(sb, item.name());
            append(sb, item.note());
            append(sb, item.unit());
        }
        for (StepView step : detail.steps()) {
            append(sb, step.action());
        }
        return sb.toString();
    }

    private void append(StringBuilder sb, String value) {
        if (value != null && !value.isBlank()) {
            sb.append(value).append('\n');
        }
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BigDecimal decimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private double round1(BigDecimal value) {
        return value.setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private List<String> cleanList(List<String> values) {
        List<String> result = new ArrayList<>();
        if (values == null) {
            return result;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                result.add(value.trim());
            }
        }
        return result;
    }

    private String resolveName(String rawName, LocalDate startDate, int days) {
        String name = clean(rawName);
        if (name == null) {
            LocalDate end = startDate.plusDays(Math.max(0, days - 1));
            if (days == 7) {
                name = String.format("%d月%d日的一周餐单", startDate.getMonthValue(), startDate.getDayOfMonth());
            } else if (startDate.equals(end)) {
                name = String.format("%d月%d日的餐单", startDate.getMonthValue(), startDate.getDayOfMonth());
            } else {
                name = String.format("%d月%d日 - %d月%d日餐单", startDate.getMonthValue(),
                        startDate.getDayOfMonth(), end.getMonthValue(), end.getDayOfMonth());
            }
        }
        return name.length() > 60 ? name.substring(0, 60) : name;
    }

    private static final class Accumulator {
        private final String name;
        private final String unit;
        private final String category;
        private BigDecimal amount;
        private final Set<String> recipes = new LinkedHashSet<>();

        private Accumulator(String name, String unit, String category) {
            this.name = name;
            this.unit = unit;
            this.category = category;
        }
    }
}
