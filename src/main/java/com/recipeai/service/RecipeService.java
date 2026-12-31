package com.recipeai.service;

import com.recipeai.common.AllergenScanner;
import com.recipeai.common.BusinessException;
import com.recipeai.common.IngredientCategory;
import com.recipeai.common.PageResult;
import com.recipeai.common.RecipeUtils;
import com.recipeai.common.UserContext;
import com.recipeai.config.CacheProperties;
import com.recipeai.domain.Recipe;
import com.recipeai.domain.RecipeIngredient;
import com.recipeai.domain.RecipeStep;
import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedNutrition;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GeneratedStep;
import com.recipeai.dto.recipe.FavoriteResult;
import com.recipeai.dto.recipe.IngredientInput;
import com.recipeai.dto.recipe.IngredientView;
import com.recipeai.dto.recipe.NutritionAudit;
import com.recipeai.dto.recipe.RecipeCard;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.dto.recipe.RecipeRequest;
import com.recipeai.dto.recipe.SimilarRecipeView;
import com.recipeai.dto.recipe.StepInput;
import com.recipeai.dto.recipe.StepView;
import com.recipeai.dto.social.LikeResult;
import com.recipeai.mapper.FavoriteMapper;
import com.recipeai.mapper.GenerationRecordMapper;
import com.recipeai.mapper.IngredientMapper;
import com.recipeai.mapper.RecipeCommentMapper;
import com.recipeai.mapper.RecipeLikeMapper;
import com.recipeai.mapper.RecipeMapper;
import com.recipeai.mapper.RecipeRevisionMapper;
import com.recipeai.mapper.StepMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RecipeService {

    private final RecipeMapper recipeMapper;
    private final IngredientMapper ingredientMapper;
    private final StepMapper stepMapper;
    private final FavoriteMapper favoriteMapper;
    private final GenerationRecordMapper generationRecordMapper;
    private final RecipeRevisionMapper revisionMapper;
    private final NutritionAuditService nutritionAuditService;
    private final RecipeLikeMapper recipeLikeMapper;
    private final RecipeCommentMapper recipeCommentMapper;
    private final CacheService cacheService;
    private final CacheProperties cacheProperties;

    public PageResult<RecipeCard> list(Long userId, int page, int size, String keyword, String cuisine,
                                       String difficulty, String tag, boolean favoriteOnly, boolean mine,
                                       String sort) {
        int safePage = Math.max(page, 1);
        int safeSize = size < 1 ? 12 : Math.min(size, 50);
        String safeKeyword = trimToNull(keyword, 60);
        String safeCuisine = trimToNull(cuisine, 30);
        String safeDifficulty = trimToNull(difficulty, 10);
        String safeTag = trimToNull(tag, 20);
        String orderBy = switch (sort == null ? "" : sort) {
            case "popular" -> "r.favorite_count DESC, r.view_count DESC, r.id DESC";
            case "calories" -> "CASE WHEN r.calories_per_serving IS NULL THEN 1 ELSE 0 END, "
                    + "r.calories_per_serving ASC, r.id DESC";
            case "time" -> "(r.prep_minutes + r.cook_minutes) ASC, r.id DESC";
            default -> "r.id DESC";
        };
        long total = recipeMapper.countSearch(userId, safeKeyword, safeCuisine, safeDifficulty, safeTag,
                favoriteOnly, mine);
        if (total == 0) {
            return PageResult.of(List.of(), 0, safePage, safeSize);
        }
        int offset = (safePage - 1) * safeSize;
        List<Recipe> rows = recipeMapper.search(userId, safeKeyword, safeCuisine, safeDifficulty, safeTag,
                favoriteOnly, mine, orderBy, safeSize, offset);
        List<RecipeCard> items = new ArrayList<>();
        for (Recipe row : rows) {
            items.add(toCard(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    /** 取全部已发布菜谱的完整详情，供餐单编排与食材匹配等只读算法使用。 */
    public List<RecipeDetail> listAllDetails(Long userId) {
        List<Recipe> rows = recipeMapper.search(userId, null, null, null, null, false, false,
                "r.id DESC", 500, 0);
        List<RecipeDetail> details = new ArrayList<>();
        for (Recipe row : rows) {
            details.add(toDetail(row, userId));
        }
        return details;
    }

    /** 查看详情，并使浏览数 +1。 */
    public RecipeDetail detail(Long id, Long userId) {
        // Redis 缓存键带“菜谱版本号”，任何写操作递增版本号即可让旧缓存立即失效（旧键由 TTL 自然过期）。
        String cacheKey = detailCacheKey(id, userId);
        RecipeDetail cached = cacheService.getJson(cacheKey, RecipeDetail.class);
        if (cached != null) {
            return cached;
        }
        Recipe recipe = recipeMapper.findView(id, userId);
        if (recipe == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "菜谱不存在或已被删除");
        }
        recipeMapper.incrementView(id);
        if (recipe.getViewCount() != null) {
            recipe.setViewCount(recipe.getViewCount() + 1);
        }
        RecipeDetail detail = toDetail(recipe, userId);
        cacheService.putJson(cacheKey, detail, Duration.ofSeconds(cacheProperties.getDetailTtlSeconds()));
        return detail;
    }

    private String detailCacheKey(Long id, Long userId) {
        long version = cacheService.version("recipe:ver:" + id);
        return "recipe:detail:" + id + ":v" + version + ":u" + (userId == null ? 0 : userId);
    }

    /** 菜谱内容或互动数据变化：递增版本号，使该菜谱的所有详情缓存失效。 */
    private void bumpRecipeVersion(Long id) {
        cacheService.bumpVersion("recipe:ver:" + id);
    }

    /** 菜谱总数、最近上新、收藏与生成统计变化：递增全局统计版本号。 */
    private void bumpStatsVersion() {
        cacheService.bumpVersion("stats:ver");
    }

    /** 不增加浏览数的详情，用于生成/编辑后的回显与导出。 */
    private RecipeDetail loadDetail(Long id, Long userId) {
        Recipe recipe = recipeMapper.findView(id, userId);
        if (recipe == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "菜谱不存在或已被删除");
        }
        return toDetail(recipe, userId);
    }

    @Transactional
    public RecipeDetail createRecipe(Long userId, RecipeRequest request, String source, String aiModel) {
        RecipeRequest safe = sanitize(request);
        Recipe recipe = new Recipe();
        applyRequest(recipe, safe);
        LocalDateTime now = LocalDateTime.now();
        recipe.setSource(source == null ? "MANUAL" : source);
        recipe.setAiModel(aiModel);
        recipe.setOwnerId(userId);
        recipe.setFavoriteCount(0);
        recipe.setViewCount(0);
        recipe.setStatus("PUBLISHED");
        recipe.setCreatedAt(now);
        recipe.setUpdatedAt(now);
        recipeMapper.insert(recipe);
        insertChildren(recipe.getId(), safe);
        bumpStatsVersion();
        return loadDetail(recipe.getId(), userId);
    }

    @Transactional
    public RecipeDetail createGenerated(Long userId, GeneratedRecipe generated, String aiModel) {
        return createRecipe(userId, fromGenerated(generated), "AI", aiModel);
    }

    /**
     * 游客预览：把 AI 生成的结构化菜谱转为仅用于展示的 RecipeDetail，不写入数据库。
     * id / 归属字段均为空，前端据此隐藏"保存进菜谱本"等入口。
     */
    public RecipeDetail previewFromGenerated(GeneratedRecipe generated) {
        RecipeRequest request = fromGenerated(generated);
        List<IngredientView> ingredients = new ArrayList<>();
        for (IngredientInput item : request.ingredients()) {
            ingredients.add(new IngredientView(null, item.name(), item.amount(), item.unit(), item.note()));
        }
        List<StepView> steps = new ArrayList<>();
        int stepNo = 1;
        for (StepInput item : request.steps()) {
            steps.add(new StepView(null, stepNo++, item.action(), item.durationMinutes()));
        }
        int prep = RecipeUtils.nvl(request.prepMinutes(), 0);
        int cook = RecipeUtils.nvl(request.cookMinutes(), 0);
        List<String> allergenTexts = new ArrayList<>();
        for (IngredientView item : ingredients) {
            allergenTexts.add(item.name());
        }
        for (StepView item : steps) {
            allergenTexts.add(item.action());
        }
        List<com.recipeai.dto.recipe.AllergenView> allergens = AllergenScanner.scan(allergenTexts);
        return new RecipeDetail(null, request.title(), request.summary(), request.cuisine(),
                request.difficulty(), prep, cook, prep + cook,
                RecipeUtils.nvl(request.servings(), 1), request.caloriesPerServing(),
                request.proteinPerServing(), request.fatPerServing(), request.carbsPerServing(),
                request.tags() == null ? List.of() : request.tags(),
                request.tips() == null ? List.of() : request.tips(),
                "AI", null, null, null, false, 0, 0, false,
                ingredients, steps, null, null, null, 0, false, 0, allergens);
    }

    @Transactional
    public RecipeDetail updateRecipe(Long id, Long userId, RecipeRequest request) {
        Recipe existing = requireRecipe(id);
        requireManagePermission(existing, userId);
        RecipeRequest safe = sanitize(request);
        applyRequest(existing, safe);
        existing.setUpdatedAt(LocalDateTime.now());
        recipeMapper.update(existing);
        ingredientMapper.deleteByRecipeId(id);
        stepMapper.deleteByRecipeId(id);
        insertChildren(id, safe);
        bumpRecipeVersion(id);
        bumpStatsVersion();
        return loadDetail(id, userId);
    }

    @Transactional
    public void deleteRecipe(Long id, Long userId) {
        Recipe existing = requireRecipe(id);
        requireManagePermission(existing, userId);
        favoriteMapper.deleteByRecipe(id);
        recipeLikeMapper.deleteByRecipe(id);
        recipeCommentMapper.deleteByRecipe(id);
        generationRecordMapper.clearRecipeReference(id);
        revisionMapper.clearNewRecipeReference(id);
        revisionMapper.deleteBySourceRecipeId(id);
        ingredientMapper.deleteByRecipeId(id);
        stepMapper.deleteByRecipeId(id);
        recipeMapper.deleteById(id);
        bumpRecipeVersion(id);
        bumpStatsVersion();
    }

    /**
     * 收藏/取消收藏的单语句切换：先尝试插入，唯一键冲突说明已经收藏，再删除。
     * 用“插入 → 捕获冲突 → 删除”替代“先查再插”，双击或并发请求时不会返回 409，
     * 收藏数以 favorite 表的实际行数重新计算，避免计数漂移。
     */
    @Transactional
    public FavoriteResult toggleFavorite(Long userId, Long recipeId) {
        Recipe recipe = recipeMapper.findById(recipeId);
        if (recipe == null || !"PUBLISHED".equals(recipe.getStatus())) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "菜谱不存在或已被删除");
        }
        boolean favorited;
        try {
            favoriteMapper.insert(userId, recipeId, LocalDateTime.now());
            favorited = true;
        } catch (DuplicateKeyException e) {
            favoriteMapper.delete(userId, recipeId);
            favorited = false;
        }
        int count = favoriteMapper.countByRecipe(recipeId);
        recipeMapper.updateFavoriteCount(recipeId, count);
        bumpRecipeVersion(recipeId);
        bumpStatsVersion();
        return new FavoriteResult(favorited, count);
    }

    /** 点赞 / 取消点赞：与收藏一样采用“先插入、唯一键冲突即删除”的并发安全写法。 */
    @Transactional
    public LikeResult toggleLike(Long userId, Long recipeId) {
        Recipe recipe = recipeMapper.findById(recipeId);
        if (recipe == null || !"PUBLISHED".equals(recipe.getStatus())) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "菜谱不存在或已被删除");
        }
        boolean liked;
        try {
            recipeLikeMapper.insert(userId, recipeId, LocalDateTime.now());
            liked = true;
        } catch (DuplicateKeyException e) {
            recipeLikeMapper.delete(userId, recipeId);
            liked = false;
        }
        int likeCount = recipeLikeMapper.countByRecipe(recipeId);
        bumpRecipeVersion(recipeId);
        return new LikeResult(liked, likeCount);
    }

    /** 社区动态：全部菜谱或我关注的人发布的菜谱。 */
    public PageResult<RecipeCard> communityFeed(Long userId, boolean followingOnly, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = size < 1 ? 12 : Math.min(size, 50);
        long total = recipeMapper.countFeed(userId, followingOnly);
        if (total == 0) {
            return PageResult.of(List.of(), 0, safePage, safeSize);
        }
        List<Recipe> rows = recipeMapper.findFeed(userId, followingOnly, safeSize, (safePage - 1) * safeSize);
        List<RecipeCard> items = new ArrayList<>();
        for (Recipe row : rows) {
            items.add(toCard(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    /** 某个作者发布的菜谱卡片（个人主页使用）。 */
    public List<RecipeCard> cardsOfOwner(Long ownerId, Long viewerId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 24));
        List<RecipeCard> cards = new ArrayList<>();
        for (Recipe row : recipeMapper.findByOwner(ownerId, viewerId, safeLimit)) {
            cards.add(toCard(row));
        }
        return cards;
    }

    public String exportMarkdown(Long id, Long userId) {
        RecipeDetail detail = loadDetail(id, userId);
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(detail.title()).append("\n\n");
        if (detail.summary() != null) {
            sb.append("> ").append(detail.summary()).append("\n\n");
        }
        sb.append("- 菜系：").append(orDash(detail.cuisine()))
                .append(" ｜ 难度：").append(orDash(detail.difficulty()))
                .append(" ｜ 用时：").append(detail.totalMinutes()).append(" 分钟")
                .append(" ｜ 份量：").append(detail.servings()).append(" 人份\n");
        if (detail.caloriesPerServing() != null) {
            sb.append("- 每份约 ").append(detail.caloriesPerServing()).append(" kcal");
            if (detail.proteinPerServing() != null) {
                sb.append(" ｜ 蛋白质 ").append(plain(detail.proteinPerServing())).append(" g");
            }
            if (detail.fatPerServing() != null) {
                sb.append(" ｜ 脂肪 ").append(plain(detail.fatPerServing())).append(" g");
            }
            if (detail.carbsPerServing() != null) {
                sb.append(" ｜ 碳水 ").append(plain(detail.carbsPerServing())).append(" g");
            }
            sb.append("\n");
        }
        if (!detail.tags().isEmpty()) {
            sb.append("- 标签：").append(String.join("、", detail.tags())).append("\n");
        }
        sb.append("\n## 食材\n\n");
        for (IngredientView item : detail.ingredients()) {
            sb.append("- ").append(item.name()).append(" ");
            if (item.amount() != null) {
                sb.append(plain(item.amount()));
            }
            if (item.unit() != null) {
                sb.append(item.unit());
            }
            if (item.note() != null) {
                sb.append("（").append(item.note()).append("）");
            }
            sb.append("\n");
        }
        sb.append("\n## 步骤\n\n");
        for (StepView step : detail.steps()) {
            sb.append(step.stepNo()).append(". ").append(step.action());
            if (step.durationMinutes() != null) {
                sb.append("（约 ").append(step.durationMinutes()).append(" 分钟）");
            }
            sb.append("\n\n");
        }
        if (!detail.tips().isEmpty()) {
            sb.append("## 小贴士\n\n");
            for (String tip : detail.tips()) {
                sb.append("- ").append(tip).append("\n");
            }
            sb.append("\n");
        }
        sb.append("---\n来源：").append(sourceLabel(detail.source()));
        if (detail.aiModel() != null) {
            sb.append("（模型：").append(detail.aiModel()).append("）");
        }
        sb.append("\n\n> 营养数据为估算值，仅供参考；如有食物过敏，请以实际配料表为准。\n");
        return sb.toString();
    }

    public static RecipeRequest fromGenerated(GeneratedRecipe generated) {
        List<IngredientInput> ingredients = new ArrayList<>();
        if (generated.ingredients() != null) {
            for (GeneratedIngredient item : generated.ingredients()) {
                ingredients.add(new IngredientInput(item.name(), item.amount(), item.unit(), item.note()));
            }
        }
        List<StepInput> steps = new ArrayList<>();
        if (generated.steps() != null) {
            for (GeneratedStep step : generated.steps()) {
                steps.add(new StepInput(step.action(), step.durationMinutes()));
            }
        }
        GeneratedNutrition n = generated.nutrition();
        return new RecipeRequest(
                generated.title(), generated.summary(), generated.cuisine(), generated.difficulty(),
                generated.prepMinutes(), generated.cookMinutes(), generated.servings(),
                n == null ? null : n.caloriesPerServing(),
                n == null ? null : n.proteinPerServing(),
                n == null ? null : n.fatPerServing(),
                n == null ? null : n.carbsPerServing(),
                generated.tags(), generated.tips(), ingredients, steps
        );
    }

    private RecipeRequest sanitize(RecipeRequest request) {
        if (request == null) {
            throw new BusinessException("菜谱内容不能为空");
        }
        String title = RecipeUtils.cleanText(request.title(), 80);
        if (title == null) {
            throw new BusinessException("菜谱标题不能为空");
        }
        List<IngredientInput> ingredients = new ArrayList<>();
        if (request.ingredients() != null) {
            for (IngredientInput item : request.ingredients()) {
                if (item == null) {
                    continue;
                }
                String name = RecipeUtils.cleanText(item.name(), 60);
                if (name == null) {
                    continue;
                }
                BigDecimal amount = item.amount();
                if (amount != null && amount.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BusinessException("食材「" + name + "」的用量必须大于 0");
                }
                String unit = RecipeUtils.cleanText(item.unit(), 20);
                if (unit == null && amount == null) {
                    unit = "适量";
                }
                ingredients.add(new IngredientInput(name, amount, unit, RecipeUtils.cleanText(item.note(), 120)));
            }
        }
        if (ingredients.isEmpty()) {
            throw new BusinessException("至少需要一种食材");
        }
        List<StepInput> steps = new ArrayList<>();
        if (request.steps() != null) {
            for (StepInput item : request.steps()) {
                if (item == null) {
                    continue;
                }
                String action = RecipeUtils.cleanText(item.action(), 500);
                if (action == null) {
                    continue;
                }
                Integer duration = item.durationMinutes();
                if (duration != null && (duration < 0 || duration > 1440)) {
                    throw new BusinessException("步骤时长应在 0 到 1440 分钟之间");
                }
                steps.add(new StepInput(action, duration));
            }
        }
        if (steps.isEmpty()) {
            throw new BusinessException("至少需要一个步骤");
        }
        Integer prep = request.prepMinutes() == null ? 0 : request.prepMinutes();
        Integer cook = request.cookMinutes() == null ? 0 : request.cookMinutes();
        Integer servings = request.servings() == null ? 2 : request.servings();
        if (prep < 0 || cook < 0 || prep > 1440 || cook > 1440) {
            throw new BusinessException("准备时间与烹饪时间应在 0 到 1440 分钟之间");
        }
        if (servings < 1 || servings > 20) {
            throw new BusinessException("份数应在 1 到 20 之间");
        }
        List<String> tags = RecipeUtils.splitTags(RecipeUtils.joinTags(request.tags()));
        List<String> tips = RecipeUtils.splitTips(RecipeUtils.joinTips(request.tips()));
        return new RecipeRequest(title, RecipeUtils.cleanText(request.summary(), 500),
                RecipeUtils.cleanText(request.cuisine(), 30), RecipeUtils.normalizeDifficulty(request.difficulty()),
                prep, cook, servings, request.caloriesPerServing(),
                request.proteinPerServing(), request.fatPerServing(), request.carbsPerServing(),
                tags, tips, ingredients, steps);
    }

    private void applyRequest(Recipe recipe, RecipeRequest request) {
        recipe.setTitle(request.title());
        recipe.setSummary(request.summary());
        recipe.setCuisine(request.cuisine() == null ? "其他" : request.cuisine());
        recipe.setDifficulty(RecipeUtils.normalizeDifficulty(request.difficulty()));
        recipe.setPrepMinutes(request.prepMinutes());
        recipe.setCookMinutes(request.cookMinutes());
        recipe.setServings(request.servings());
        recipe.setCaloriesPerServing(request.caloriesPerServing());
        recipe.setProteinPerServing(request.proteinPerServing());
        recipe.setFatPerServing(request.fatPerServing());
        recipe.setCarbsPerServing(request.carbsPerServing());
        recipe.setTags(RecipeUtils.joinTags(request.tags()));
        recipe.setTips(RecipeUtils.joinTips(request.tips()));
    }

    private void insertChildren(Long recipeId, RecipeRequest request) {
        List<RecipeIngredient> ingredients = new ArrayList<>();
        for (int i = 0; i < request.ingredients().size(); i++) {
            IngredientInput item = request.ingredients().get(i);
            RecipeIngredient entity = new RecipeIngredient();
            entity.setRecipeId(recipeId);
            entity.setName(item.name());
            entity.setAmount(item.amount());
            entity.setUnit(item.unit());
            entity.setNote(item.note());
            entity.setSortOrder(i);
            ingredients.add(entity);
        }
        ingredientMapper.insertBatch(ingredients);

        List<RecipeStep> steps = new ArrayList<>();
        for (int i = 0; i < request.steps().size(); i++) {
            StepInput item = request.steps().get(i);
            RecipeStep entity = new RecipeStep();
            entity.setRecipeId(recipeId);
            entity.setStepNo(i + 1);
            entity.setAction(item.action());
            entity.setDurationMinutes(item.durationMinutes());
            entity.setSortOrder(i);
            steps.add(entity);
        }
        stepMapper.insertBatch(steps);
    }

    private RecipeCard toCard(Recipe recipe) {
        return new RecipeCard(recipe.getId(), recipe.getTitle(), recipe.getSummary(), recipe.getCuisine(),
                recipe.getDifficulty(), RecipeUtils.nvl(recipe.getPrepMinutes(), 0),
                RecipeUtils.nvl(recipe.getCookMinutes(), 0),
                RecipeUtils.nvl(recipe.getPrepMinutes(), 0) + RecipeUtils.nvl(recipe.getCookMinutes(), 0),
                RecipeUtils.nvl(recipe.getServings(), 1), recipe.getCaloriesPerServing(),
                recipe.getProteinPerServing(), RecipeUtils.splitTags(recipe.getTags()), recipe.getSource(),
                recipe.getAiModel(), recipe.getOwnerId(), recipe.getOwnerName(),
                Boolean.TRUE.equals(recipe.getFavorited()), RecipeUtils.nvl(recipe.getFavoriteCount(), 0),
                RecipeUtils.nvl(recipe.getViewCount(), 0), RecipeUtils.nvl(recipe.getLikeCount(), 0),
                Boolean.TRUE.equals(recipe.getLiked()), RecipeUtils.nvl(recipe.getCommentCount(), 0),
                recipe.getCreatedAt());
    }

    private RecipeDetail toDetail(Recipe recipe, Long userId) {
        List<IngredientView> ingredients = new ArrayList<>();
        for (RecipeIngredient item : ingredientMapper.findByRecipeId(recipe.getId())) {
            ingredients.add(new IngredientView(item.getId(), item.getName(), item.getAmount(),
                    item.getUnit(), item.getNote()));
        }
        List<StepView> steps = new ArrayList<>();
        for (RecipeStep item : stepMapper.findByRecipeId(recipe.getId())) {
            steps.add(new StepView(item.getId(), RecipeUtils.nvl(item.getStepNo(), 0), item.getAction(),
                    item.getDurationMinutes()));
        }
        boolean editable = userId != null
                && (userId.equals(recipe.getOwnerId()) || UserContext.isAdmin());
        NutritionAudit audit = nutritionAuditService.audit(ingredients,
                RecipeUtils.nvl(recipe.getServings(), 1), recipe.getCaloriesPerServing());
        List<String> allergenTexts = new ArrayList<>();
        allergenTexts.add(recipe.getTitle());
        allergenTexts.add(recipe.getSummary());
        allergenTexts.add(recipe.getTips());
        for (IngredientView item : ingredients) {
            allergenTexts.add(item.name());
            allergenTexts.add(item.note());
        }
        for (StepView step : steps) {
            allergenTexts.add(step.action());
        }
        List<com.recipeai.dto.recipe.AllergenView> allergens = AllergenScanner.scan(allergenTexts);
        return new RecipeDetail(recipe.getId(), recipe.getTitle(), recipe.getSummary(), recipe.getCuisine(),
                recipe.getDifficulty(), RecipeUtils.nvl(recipe.getPrepMinutes(), 0),
                RecipeUtils.nvl(recipe.getCookMinutes(), 0),
                RecipeUtils.nvl(recipe.getPrepMinutes(), 0) + RecipeUtils.nvl(recipe.getCookMinutes(), 0),
                RecipeUtils.nvl(recipe.getServings(), 1), recipe.getCaloriesPerServing(),
                recipe.getProteinPerServing(), recipe.getFatPerServing(), recipe.getCarbsPerServing(),
                RecipeUtils.splitTags(recipe.getTags()), RecipeUtils.splitTips(recipe.getTips()),
                recipe.getSource(), recipe.getAiModel(), recipe.getOwnerId(), recipe.getOwnerName(),
                Boolean.TRUE.equals(recipe.getFavorited()), RecipeUtils.nvl(recipe.getFavoriteCount(), 0),
                RecipeUtils.nvl(recipe.getViewCount(), 0), editable, ingredients, steps,
                recipe.getCreatedAt(), recipe.getUpdatedAt(), audit,
                RecipeUtils.nvl(recipe.getLikeCount(), 0), Boolean.TRUE.equals(recipe.getLiked()),
                RecipeUtils.nvl(recipe.getCommentCount(), 0), allergens);
    }

    /**
     * 相似菜谱推荐（本地算法，不调用大模型）：按主料重合、标签重合、同菜系、同难度与热量接近度打分。
     */
    public List<SimilarRecipeView> similar(Long id, Long userId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 6));
        RecipeDetail base = loadDetail(id, userId);
        Set<String> baseIngredients = mainIngredientKeys(base.ingredients());
        Set<String> baseTags = new LinkedHashSet<>(base.tags());
        List<SimilarRecipeView> scored = new ArrayList<>();
        List<RecipeDetail> all = listAllDetails(userId);
        List<ScoredRecipe> candidates = new ArrayList<>();
        for (RecipeDetail other : all) {
            if (other.id().equals(base.id())) {
                continue;
            }
            Set<String> otherIngredients = mainIngredientKeys(other.ingredients());
            List<String> shared = new ArrayList<>();
            for (String name : baseIngredients) {
                if (otherIngredients.contains(name)) {
                    shared.add(name);
                }
            }
            int score = shared.size() * 3;
            for (String tag : other.tags()) {
                if (baseTags.contains(tag)) {
                    score += 2;
                }
            }
            if (base.cuisine() != null && base.cuisine().equals(other.cuisine())) {
                score += 3;
            }
            if (base.difficulty() != null && base.difficulty().equals(other.difficulty())) {
                score += 1;
            }
            if (base.caloriesPerServing() != null && other.caloriesPerServing() != null
                    && base.caloriesPerServing() > 0) {
                double diff = Math.abs(base.caloriesPerServing() - other.caloriesPerServing())
                        / (double) base.caloriesPerServing();
                if (diff <= 0.2) {
                    score += 2;
                } else if (diff <= 0.4) {
                    score += 1;
                }
            }
            if (score > 0) {
                candidates.add(new ScoredRecipe(score, shared, other));
            }
        }
        candidates.sort(Comparator.comparingInt(ScoredRecipe::score).reversed()
                .thenComparing(item -> item.detail().id(), Comparator.reverseOrder()));
        for (ScoredRecipe item : candidates) {
            if (scored.size() >= safeLimit) {
                break;
            }
            RecipeDetail detail = item.detail();
            scored.add(new SimilarRecipeView(detail.id(), detail.title(), detail.summary(), detail.cuisine(),
                    detail.difficulty(), detail.caloriesPerServing(), detail.totalMinutes(), detail.tags(),
                    item.sharedIngredients()));
        }
        return scored;
    }

    private record ScoredRecipe(int score, List<String> sharedIngredients, RecipeDetail detail) {
    }

    /** 用于相似度比较的主料名：去掉水与常备调味料，只保留能代表菜品特征的食材。 */
    private Set<String> mainIngredientKeys(List<IngredientView> ingredients) {
        Set<String> keys = new LinkedHashSet<>();
        if (ingredients == null) {
            return keys;
        }
        for (IngredientView item : ingredients) {
            if (item == null) {
                continue;
            }
            String name = IngredientCategory.cleanName(item.name());
            if (name.isEmpty() || IngredientCategory.isPantry(name)) {
                continue;
            }
            keys.add(name);
        }
        return keys;
    }

    private Recipe requireRecipe(Long id) {
        Recipe recipe = recipeMapper.findById(id);
        if (recipe == null || !"PUBLISHED".equals(recipe.getStatus())) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "菜谱不存在或已被删除");
        }
        return recipe;
    }

    private void requireManagePermission(Recipe recipe, Long userId) {
        if (userId == null || (!userId.equals(recipe.getOwnerId()) && !UserContext.isAdmin())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只有菜谱的作者或管理员可以执行此操作");
        }
    }

    private String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private String plain(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private String sourceLabel(String source) {
        if ("AI".equals(source)) {
            return "AI 生成";
        }
        if ("SEED".equals(source)) {
            return "精选示例";
        }
        return "手动录入";
    }
}
