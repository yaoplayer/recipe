package com.recipeai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.common.BusinessException;
import com.recipeai.common.RecipeUtils;
import com.recipeai.config.LlmProperties;
import com.recipeai.domain.PromptTemplate;
import com.recipeai.domain.Recipe;
import com.recipeai.domain.RecipeRevision;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GenerationOutcome;
import com.recipeai.dto.generation.GenerationRequest;
import com.recipeai.dto.recipe.IngredientView;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.dto.recipe.StepView;
import com.recipeai.dto.revision.RecipeOriginView;
import com.recipeai.dto.revision.RecipeVersionsView;
import com.recipeai.llm.LlmClient;
import com.recipeai.llm.LlmException;
import com.recipeai.llm.LlmMessage;
import com.recipeai.llm.LlmRequest;
import com.recipeai.llm.LlmResponse;
import com.recipeai.llm.PromptBuilder;
import com.recipeai.llm.RecipeFormatException;
import com.recipeai.llm.RecipeJsonParser;
import com.recipeai.llm.RecipeNormalizer;
import com.recipeai.llm.RecipeValidator;
import com.recipeai.mapper.RecipeMapper;
import com.recipeai.mapper.RecipeRevisionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 菜谱改写：以一份已有菜谱为底稿，根据用户的自然语言要求生成一份新的菜谱（原菜谱不修改）。
 * 仍走与生成相同的解析 → 清洗 → 规则校验 → 重试闭环，并在 recipe_revision 表记录来源与结果。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RevisionService {

    private static final Pattern SERVINGS_PATTERN = Pattern.compile("(\\d{1,2}|[一二两三四五六七八九十]{1,2})\\s*人份");
    private static final Pattern KCAL_PATTERN = Pattern.compile("(\\d{2,4})\\s*(?:千卡|大卡|kcal|KCAL|卡)");
    private static final Pattern MINUTES_LIMIT_PATTERN = Pattern.compile(
            "(?:(?:不超过|最多|控制在)\\s*(\\d{2,3})\\s*分钟)|(?:(\\d{2,3})\\s*分钟(?:内|以内|之内))");
    private static final Map<String, Integer> CHINESE_NUMBERS = Map.ofEntries(
            Map.entry("一", 1), Map.entry("二", 2), Map.entry("两", 2), Map.entry("三", 3),
            Map.entry("四", 4), Map.entry("五", 5), Map.entry("六", 6), Map.entry("七", 7),
            Map.entry("八", 8), Map.entry("九", 9), Map.entry("十", 10), Map.entry("十一", 11),
            Map.entry("十二", 12));

    private final RecipeService recipeService;
    private final RecipeRevisionMapper revisionMapper;
    private final RecipeMapper recipeMapper;
    private final PromptService promptService;
    private final PromptBuilder promptBuilder;
    private final LlmClient llmClient;
    private final LlmProperties llmProperties;
    private final RecipeJsonParser recipeJsonParser;
    private final RecipeNormalizer recipeNormalizer;
    private final RecipeValidator recipeValidator;
    private final ObjectMapper objectMapper;

    public GenerationOutcome revise(Long userId, Long recipeId, String rawInstruction, String lang) {
        String instruction = rawInstruction == null ? "" : rawInstruction.trim();
        if (instruction.isEmpty()) {
            throw new BusinessException("请告诉拾味想怎么改这道菜");
        }
        if (instruction.length() > 300) {
            throw new BusinessException("改写要求不能超过 300 个字");
        }

        RecipeDetail source = recipeService.detail(recipeId, userId);
        RevisionConstraints constraints = parseConstraints(instruction, source);
        GenerationRequest context = new GenerationRequest(
                source.title(),
                source.ingredients().stream().map(IngredientView::name).distinct().limit(12).toList(),
                source.cuisine(),
                null,
                null,
                constraints.servings(),
                constraints.maxCalories(),
                constraints.maxMinutes(),
                null,
                constraints.dietary(),
                List.of(),
                truncate("根据原菜谱改写：" + instruction, 300),
                lang
        );

        PromptTemplate template = promptService.getActiveEntity();
        List<LlmMessage> messages = buildMessages(template, source, instruction, constraints, lang);
        double temperature = template.getTemperature() == null
                ? llmProperties.getTemperature() : template.getTemperature().doubleValue();
        int maxTokens = template.getMaxTokens() == null ? llmProperties.getMaxTokens() : template.getMaxTokens();
        int maxAttempts = Math.max(1, llmProperties.getMaxAttempts());

        int attempts = 0;
        long latencyMs = 0;
        Integer promptTokens = null;
        Integer completionTokens = null;
        String currentModel = null;
        String raw = null;
        String lastError = "改写失败，请稍后重试";

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            attempts = attempt;
            raw = null;
            long callStarted = System.currentTimeMillis();
            LlmResponse response;
            try {
                response = llmClient.chat(new LlmRequest(messages, temperature, maxTokens,
                        llmProperties.isJsonMode(), context));
            } catch (LlmException e) {
                latencyMs += System.currentTimeMillis() - callStarted;
                lastError = truncate(e.getMessage(), 590);
                log.warn("菜谱改写第 {} 次调用模型失败：{}", attempt, lastError);
                continue;
            }
            latencyMs += System.currentTimeMillis() - callStarted;
            raw = response.content();
            if (response.model() != null && !response.model().isBlank()) {
                currentModel = response.model();
            }
            if (response.promptTokens() != null) {
                promptTokens = (promptTokens == null ? 0 : promptTokens) + response.promptTokens();
            }
            if (response.completionTokens() != null) {
                completionTokens = (completionTokens == null ? 0 : completionTokens)
                        + response.completionTokens();
            }

            GeneratedRecipe normalized;
            List<String> errors;
            try {
                GeneratedRecipe parsed = recipeJsonParser.parse(raw);
                normalized = recipeNormalizer.normalize(parsed);
                errors = recipeValidator.validate(normalized, context);
            } catch (RecipeFormatException e) {
                lastError = truncate(e.getMessage(), 590);
                log.warn("菜谱改写第 {} 次格式校验失败：{}", attempt, lastError);
                if (attempt < maxAttempts) {
                    messages = promptBuilder.withRepair(messages, raw, List.of(lastError));
                }
                continue;
            }
            if (!errors.isEmpty()) {
                lastError = truncate(String.join("；", errors), 590);
                log.warn("菜谱改写第 {} 次规则校验失败：{}", attempt, lastError);
                if (attempt < maxAttempts) {
                    messages = promptBuilder.withRepair(messages, raw, errors);
                }
                continue;
            }

            RecipeDetail created = recipeService.createGenerated(userId, normalized, currentModel);
            RecipeRevision record = newRecord(source.id(), userId, instruction, "SUCCESS", created.id(),
                    currentModel, attempts, latencyMs, promptTokens, completionTokens, null);
            revisionMapper.insert(record);
            return new GenerationOutcome(record.getId(), "SUCCESS", created.id(), created, null,
                    llmClient.provider(), currentModel, attempts, latencyMs, promptTokens, completionTokens);
        }

        RecipeRevision record = newRecord(source.id(), userId, instruction, "FAILED", null,
                currentModel, attempts, latencyMs, promptTokens, completionTokens, lastError);
        revisionMapper.insert(record);
        return new GenerationOutcome(record.getId(), "FAILED", null, null, lastError,
                llmClient.provider(), currentModel, attempts, latencyMs, promptTokens, completionTokens);
    }

    public RecipeOriginView getOrigin(Long newRecipeId) {
        RecipeRevision revision = revisionMapper.findOrigin(newRecipeId);
        if (revision == null) {
            return null;
        }
        return new RecipeOriginView(revision.getSourceRecipeId(),
                revision.getSourceTitle() == null ? "原菜谱" : revision.getSourceTitle(),
                revision.getInstruction(), revision.getCreatedAt());
    }

    /**
     * 构建某道菜谱的版本链：先沿来源向上找到最初的原始菜谱，再沿改写关系逐层展开，
     * 按时间顺序列出每一次改写产物，便于在详情页之间跳转与继续改写。
     */
    public RecipeVersionsView getVersions(Long recipeId) {
        Long cursor = recipeId;
        Set<Long> guard = new HashSet<>();
        RecipeRevision origin;
        while (guard.add(cursor) && (origin = revisionMapper.findOrigin(cursor)) != null
                && origin.getSourceRecipeId() != null && guard.size() < 30) {
            cursor = origin.getSourceRecipeId();
        }
        Long rootId = cursor;
        List<RecipeVersionsView.VersionItem> versions = new ArrayList<>();
        Recipe root = recipeMapper.findById(rootId);
        versions.add(new RecipeVersionsView.VersionItem(rootId, root == null ? "原菜谱" : root.getTitle(),
                null, root == null ? null : root.getCreatedAt(), rootId.equals(recipeId)));
        Set<Long> seen = new HashSet<>();
        seen.add(rootId);
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(rootId);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            for (RecipeRevision revision : revisionMapper.findSuccessBySource(current)) {
                Long newId = revision.getNewRecipeId();
                if (newId == null || !seen.add(newId)) {
                    continue;
                }
                versions.add(new RecipeVersionsView.VersionItem(newId,
                        revision.getNewTitle() == null ? "改写版本" : revision.getNewTitle(),
                        revision.getInstruction(), revision.getCreatedAt(), newId.equals(recipeId)));
                queue.add(newId);
            }
        }
        return new RecipeVersionsView(recipeId, rootId, versions);
    }

    private List<LlmMessage> buildMessages(PromptTemplate template, RecipeDetail source,
                                          String instruction, RevisionConstraints constraints, String lang) {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("title", source.title());
        original.put("summary", source.summary());
        original.put("cuisine", source.cuisine());
        original.put("difficulty", source.difficulty());
        original.put("prepMinutes", source.prepMinutes());
        original.put("cookMinutes", source.cookMinutes());
        original.put("servings", source.servings());
        original.put("tags", source.tags());
        List<Map<String, Object>> ingredients = new ArrayList<>();
        for (IngredientView item : source.ingredients()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", item.name());
            row.put("amount", item.amount());
            row.put("unit", item.unit());
            row.put("note", item.note());
            ingredients.add(row);
        }
        original.put("ingredients", ingredients);
        List<Map<String, Object>> steps = new ArrayList<>();
        for (StepView step : source.steps()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("action", step.action());
            row.put("durationMinutes", step.durationMinutes());
            steps.add(row);
        }
        original.put("steps", steps);
        original.put("tips", source.tips());
        Map<String, Object> nutrition = new LinkedHashMap<>();
        nutrition.put("caloriesPerServing", source.caloriesPerServing());
        nutrition.put("proteinPerServing", source.proteinPerServing());
        nutrition.put("fatPerServing", source.fatPerServing());
        nutrition.put("carbsPerServing", source.carbsPerServing());
        original.put("nutrition", nutrition);

        String originalJson;
        try {
            originalJson = objectMapper.writeValueAsString(original);
        } catch (Exception e) {
            throw new IllegalStateException("原菜谱序列化失败", e);
        }

        String system = template.getSystemPrompt()
                + "\n\n【菜谱修订模式】\n"
                + "你现在的任务不是从零创作，而是在严格遵守上面的输出 Schema 与硬性规则的前提下，"
                + "基于用户给出的“原始菜谱”和“修订要求”，写出一份完整的新菜谱。"
                + "保留原菜谱中仍然适用的风格、食材、步骤与提示，只按修订要求做出调整；"
                + "不要只输出变化的部分。只能输出一个合法 JSON 对象，不能输出解释或 Markdown 代码块。"
                + PromptBuilder.languageRule(lang);

        StringBuilder user = new StringBuilder();
        user.append("下面是一份已经验证过的原始菜谱。请按【修订要求】改写它。\n\n");
        user.append("【原始菜谱 JSON】\n").append(originalJson).append("\n\n");
        user.append("【修订要求】\n").append(instruction).append("\n\n");
        user.append("【本次必须满足的参数】\n");
        user.append("- servings 必须恰好等于 ").append(constraints.servings()).append("。\n");
        user.append("- 尽量保持原始菜谱的难度「").append(source.difficulty()).append("」不变，除非修订要求明确要求改变。\n");
        if (!constraints.dietary().isEmpty()) {
            user.append("- 必须遵守饮食限制：").append(String.join("、", constraints.dietary()))
                    .append("；标题、简介、食材、备注、步骤中都不能出现冲突食材。\n");
        }
        if (constraints.maxCalories() != null) {
            user.append("- nutrition.caloriesPerServing 不得超过 ").append(constraints.maxCalories())
                    .append(" kcal（每份）。\n");
        }
        if (constraints.maxMinutes() != null) {
            user.append("- prepMinutes + cookMinutes 不得超过 ").append(constraints.maxMinutes()).append(" 分钟。\n");
        }
        if ("en".equalsIgnoreCase(lang)) {
            user.append("- 请用英文输出菜名、简介、食材、备注、步骤、小贴士与标签；cuisine 与 difficulty 保持中文标准值不变。\n");
        }
        user.append("- 食材用量、步骤、小贴士、营养估算都要随修改同步更新；不要编造不存在的食材。\n");
        user.append("- 输出修改后的完整菜谱 JSON，不要输出任何解释。");

        return List.of(new LlmMessage("system", system), new LlmMessage("user", user.toString()));
    }

    private RevisionConstraints parseConstraints(String instruction, RecipeDetail source) {
        int servings = source.servings() <= 0 ? 2 : source.servings();
        Matcher servingsMatcher = SERVINGS_PATTERN.matcher(instruction);
        if (servingsMatcher.find()) {
            String rawNumber = servingsMatcher.group(1);
            Integer parsed = parseNumber(rawNumber);
            if (parsed != null && parsed >= 1 && parsed <= 20) {
                servings = parsed;
            }
        }

        Integer maxCalories = null;
        Matcher kcalMatcher = KCAL_PATTERN.matcher(instruction);
        if (kcalMatcher.find()) {
            try {
                int value = Integer.parseInt(kcalMatcher.group(1));
                if (value >= 50 && value <= 5000) {
                    maxCalories = value;
                }
            } catch (NumberFormatException ignored) {
                // 使用下面的默认策略
            }
        }
        if (maxCalories == null && containsAny(instruction, "少油", "少盐", "减脂", "低脂", "低卡", "低热量", "减重")) {
            Integer originalCalories = source.caloriesPerServing();
            if (originalCalories != null && originalCalories > 120) {
                maxCalories = Math.max(100, (int) Math.round(originalCalories * 0.85));
            }
        }

        Integer maxMinutes = null;
        Matcher minutesMatcher = MINUTES_LIMIT_PATTERN.matcher(instruction);
        if (minutesMatcher.find()) {
            String value = minutesMatcher.group(1) != null ? minutesMatcher.group(1) : minutesMatcher.group(2);
            try {
                int minutes = Integer.parseInt(value);
                if (minutes >= 5 && minutes <= 720) {
                    maxMinutes = minutes;
                }
            } catch (NumberFormatException ignored) {
                // 忽略无法解析的时长
            }
        }

        Set<String> dietary = new LinkedHashSet<>();
        if (containsAny(instruction, "纯素", "全素")) {
            dietary.add("纯素");
        } else if (containsAny(instruction, "素食", "蛋奶素")) {
            dietary.add("素食");
        }
        if (containsAny(instruction, "无乳", "不含乳", "乳糖不耐", "不吃乳")) {
            dietary.add("无乳制品");
        }
        if (containsAny(instruction, "无蛋", "不吃蛋", "不加蛋", "不放蛋", "蛋过敏")) {
            dietary.add("无蛋");
        }
        if (containsAny(instruction, "无麸质", "不含麸质")) {
            dietary.add("无麸质");
        }
        if (instruction.contains("清真")) {
            dietary.add("清真");
        }
        if (containsAny(instruction, "不吃辣", "不辣", "免辣", "无辣", "不放辣", "不加辣")) {
            dietary.add("不吃辣");
        }
        if (containsAny(instruction, "无坚果", "不吃坚果", "坚果过敏")) {
            dietary.add("无坚果");
        }
        if (containsAny(instruction, "无海鲜", "不吃海鲜", "海鲜过敏", "不吃水产")) {
            dietary.add("无海鲜");
        }

        return new RevisionConstraints(servings, maxCalories, maxMinutes,
                new ArrayList<>(dietary));
    }

    private Integer parseNumber(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.chars().allMatch(Character::isDigit)) {
            try {
                return Integer.parseInt(raw);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return CHINESE_NUMBERS.get(raw);
    }

    private boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private RecipeRevision newRecord(Long sourceRecipeId, Long userId, String instruction, String status,
                                     Long newRecipeId, String model, int attempts, long latencyMs,
                                     Integer promptTokens, Integer completionTokens, String errorMessage) {
        RecipeRevision record = new RecipeRevision();
        record.setSourceRecipeId(sourceRecipeId);
        record.setNewRecipeId(newRecipeId);
        record.setUserId(userId);
        record.setInstruction(instruction);
        record.setStatus(status);
        record.setProvider(llmClient.provider());
        record.setModel(model);
        record.setAttempts(attempts);
        record.setLatencyMs(latencyMs);
        record.setPromptTokens(promptTokens);
        record.setCompletionTokens(completionTokens);
        record.setErrorMessage(errorMessage);
        record.setCreatedAt(LocalDateTime.now());
        return record;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength) + "…";
    }

    private record RevisionConstraints(int servings, Integer maxCalories, Integer maxMinutes,
                                       List<String> dietary) {
    }
}
