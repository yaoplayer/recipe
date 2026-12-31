package com.recipeai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.common.BusinessException;
import com.recipeai.config.LlmProperties;
import com.recipeai.domain.EvalRun;
import com.recipeai.domain.PromptTemplate;
import com.recipeai.dto.eval.EvalOverview;
import com.recipeai.dto.eval.EvalReport;
import com.recipeai.dto.eval.EvalTaskResult;
import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GenerationRequest;
import com.recipeai.dto.recipe.IngredientView;
import com.recipeai.dto.recipe.NutritionAudit;
import com.recipeai.llm.LlmClient;
import com.recipeai.llm.LlmException;
import com.recipeai.llm.LlmMessage;
import com.recipeai.llm.LlmRequest;
import com.recipeai.llm.LlmResponse;
import com.recipeai.llm.MockRecipeComposer;
import com.recipeai.llm.OpenAiCompatibleClient;
import com.recipeai.llm.PromptBuilder;
import com.recipeai.llm.RecipeFormatException;
import com.recipeai.llm.RecipeJsonParser;
import com.recipeai.llm.RecipeNormalizer;
import com.recipeai.llm.RecipeValidator;
import com.recipeai.mapper.EvalRunMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 模型对比评测：用固定的 10 条典型需求，分别让离线 Mock 与真实模型走同一套
 * “提示词 → 解析 → 归一化 → 规则校验 → 带错重试”流水线，统计一次通过率、平均尝试次数、
 * 平均耗时、Token 消耗与营养交叉核算偏差数，结果保存到 eval_run 表。
 *
 * <p>评测不会写入菜谱库与生成记录，避免污染用户数据；真实模型调用仅在点击页面按钮时触发。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvalService {

    private record EvalTask(String idea, String cuisine, String taste, String difficulty, Integer servings,
                            Integer maxCalories, Integer maxMinutes, String mealType,
                            List<String> dietary, List<String> avoid) {
    }

    private static final List<EvalTask> TASKS = List.of(
            new EvalTask("番茄炒蛋", null, null, "简单", 2, null, null, null, List.of(), List.of()),
            new EvalTask("素食版麻婆豆腐", "川菜", null, "中等", 2, 500, null, null, List.of("素食"), List.of()),
            new EvalTask("宫保鸡丁", "川菜", null, "中等", 2, null, null, null, List.of(), List.of("花生")),
            new EvalTask("减脂晚餐：香煎鸡胸肉配时蔬", null, "清淡", "简单", 2, 450, 30, "晚餐", List.of(), List.of()),
            new EvalTask("红烧肉", null, null, "中等", 3, null, 120, null, List.of(), List.of()),
            new EvalTask("清蒸鲈鱼", "粤菜", "清淡", "简单", 2, null, 30, null, List.of(), List.of()),
            new EvalTask("鱼香肉丝（不辣）", "川菜", null, "中等", 2, null, null, null, List.of("不吃辣"), List.of()),
            new EvalTask("燕麦水果早餐杯", null, null, "简单", 1, 400, 15, "早餐", List.of("纯素"), List.of()),
            new EvalTask("高蛋白快手菜：西兰花炒虾仁", null, "咸鲜", "简单", 2, 400, 20, null, List.of(), List.of()),
            new EvalTask("香辣川菜小炒", "川菜", "香辣", "中等", 2, null, 30, null, List.of(), List.of())
    );

    private final PromptBuilder promptBuilder;
    private final PromptService promptService;
    private final RecipeJsonParser recipeJsonParser;
    private final RecipeNormalizer recipeNormalizer;
    private final RecipeValidator recipeValidator;
    private final NutritionAuditService nutritionAuditService;
    private final MockRecipeComposer mockRecipeComposer;
    private final ObjectMapper objectMapper;
    private final LlmProperties llmProperties;
    private final EvalRunMapper evalRunMapper;

    /** 真实模型是否可用：必须显式关闭 mock 且配置了 API Key。 */
    public boolean realAvailable() {
        return !llmProperties.isMock() && hasText(llmProperties.getApiKey());
    }

    public EvalOverview latest() {
        return new EvalOverview(realAvailable(), llmProperties.getModel(), true,
                readLatest("mock"), readLatest("real"));
    }

    /** 历次评测趋势：按时间正序返回最近 50 次的汇总指标。 */
    public List<com.recipeai.dto.eval.EvalTrendPoint> history() {
        List<com.recipeai.dto.eval.EvalTrendPoint> points = new ArrayList<>();
        for (EvalRun run : evalRunMapper.selectRecent()) {
            if (run.getResultJson() == null) {
                continue;
            }
            try {
                EvalReport r = objectMapper.readValue(run.getResultJson(), EvalReport.class);
                points.add(new com.recipeai.dto.eval.EvalTrendPoint(
                        run.getId(), r.provider(), r.model(), r.passRate(), r.firstPassRate(),
                        r.avgAttempts(), r.avgLatencyMs(),
                        (r.promptTokens() == 0 ? 0 : r.promptTokens()) + r.completionTokens(),
                        r.deviationCount(), run.getCreatedAt()));
            } catch (Exception e) {
                log.warn("评测记录 {} 解析失败：{}", run.getId(), e.getMessage());
            }
        }
        return points;
    }

    public List<EvalReport> run(String provider) {
        String target = provider == null || provider.isBlank() ? "both" : provider.trim().toLowerCase();
        if (!List.of("mock", "real", "both").contains(target)) {
            throw new BusinessException("评测类型只支持 mock / real / both");
        }
        List<EvalReport> reports = new ArrayList<>();
        if ("mock".equals(target) || "both".equals(target)) {
            reports.add(runOne("mock"));
        }
        if ("real".equals(target) || "both".equals(target)) {
            if (!realAvailable()) {
                if ("real".equals(target)) {
                    throw new BusinessException("当前未启用真实模型（需要 LLM_MOCK=false 并配置 LLM_API_KEY）");
                }
            } else {
                reports.add(runOne("real"));
            }
        }
        return reports;
    }

    private EvalReport readLatest(String provider) {
        EvalRun run = evalRunMapper.findLatestByProvider(provider);
        if (run == null || run.getResultJson() == null) {
            return null;
        }
        try {
            return objectMapper.readValue(run.getResultJson(), EvalReport.class);
        } catch (Exception e) {
            log.warn("评测记录 {} 解析失败：{}", run.getId(), e.getMessage());
            return null;
        }
    }

    private EvalReport runOne(String provider) {
        PromptTemplate template = promptService.getActiveEntity();
        double temperature = template.getTemperature() == null
                ? llmProperties.getTemperature() : template.getTemperature().doubleValue();
        int maxTokens = template.getMaxTokens() == null ? llmProperties.getMaxTokens() : template.getMaxTokens();
        int maxAttempts = Math.max(1, llmProperties.getMaxAttempts());
        LlmClient realClient = "real".equals(provider)
                ? new OpenAiCompatibleClient(llmProperties, objectMapper) : null;

        List<EvalTaskResult> results = new ArrayList<>();
        String usedModel = "mock-chef-v1";
        int passed = 0;
        int firstPass = 0;
        long totalAttempts = 0;
        long totalLatency = 0;
        int totalPromptTokens = 0;
        int totalCompletionTokens = 0;
        int deviationCount = 0;

        for (EvalTask task : TASKS) {
            GenerationRequest request = toRequest(task);
            List<LlmMessage> messages = promptBuilder.buildMessages(template, request);
            int attempts = 0;
            long latencyMs = 0;
            int promptTokens = 0;
            int completionTokens = 0;
            String lastError = "生成失败";
            boolean success = false;
            boolean succeededFirst = false;
            GeneratedRecipe lastValid = null;

            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                attempts = attempt;
                String raw;
                long started = System.currentTimeMillis();
                try {
                    if (realClient == null) {
                        GeneratedRecipe composed = mockRecipeComposer.compose(request);
                        raw = objectMapper.writeValueAsString(composed);
                        int promptChars = messages.stream()
                                .mapToInt(m -> m.content() == null ? 0 : m.content().length()).sum();
                        promptTokens += Math.max(1, promptChars / 2);
                        completionTokens += Math.max(1, raw.length() / 2);
                    } else {
                        LlmResponse response = realClient.chat(new LlmRequest(messages, temperature, maxTokens,
                                llmProperties.isJsonMode(), request));
                        raw = response.content();
                        if (response.model() != null && !response.model().isBlank()) {
                            usedModel = response.model();
                        }
                        if (response.promptTokens() != null) {
                            promptTokens += response.promptTokens();
                        }
                        if (response.completionTokens() != null) {
                            completionTokens += response.completionTokens();
                        }
                    }
                } catch (LlmException e) {
                    latencyMs += System.currentTimeMillis() - started;
                    lastError = truncate(e.getMessage(), 180);
                    continue;
                } catch (Exception e) {
                    latencyMs += System.currentTimeMillis() - started;
                    lastError = "评测调用异常：" + truncate(e.getMessage(), 160);
                    continue;
                }
                latencyMs += System.currentTimeMillis() - started;

                try {
                    GeneratedRecipe normalized = recipeNormalizer.normalize(recipeJsonParser.parse(raw));
                    List<String> errors = recipeValidator.validate(normalized, request);
                    if (errors.isEmpty()) {
                        success = true;
                        succeededFirst = attempt == 1;
                        lastValid = normalized;
                        break;
                    }
                    lastError = truncate(String.join("；", errors), 180);
                    if (attempt < maxAttempts) {
                        messages = promptBuilder.withRepair(messages, raw, errors);
                    }
                } catch (RecipeFormatException e) {
                    lastError = truncate(e.getMessage(), 180);
                    if (attempt < maxAttempts) {
                        messages = promptBuilder.withRepair(messages, raw, List.of(lastError));
                    }
                }
            }

            String auditStatus = null;
            Integer calories = null;
            if (success && lastValid != null) {
                passed++;
                if (succeededFirst) {
                    firstPass++;
                }
                calories = lastValid.nutrition() == null ? null : lastValid.nutrition().caloriesPerServing();
                auditStatus = auditStatus(lastValid, task.servings());
                if (NutritionAudit.DEVIATION.equals(auditStatus)) {
                    deviationCount++;
                }
            } else {
                calories = null;
            }
            totalAttempts += attempts;
            totalLatency += latencyMs;
            totalPromptTokens += promptTokens;
            totalCompletionTokens += completionTokens;
            results.add(new EvalTaskResult(task.idea(), success, succeededFirst, attempts, latencyMs,
                    promptTokens, completionTokens, calories, auditStatus, success ? null : lastError));
        }

        int total = TASKS.size();
        EvalReport report = new EvalReport(provider, usedModel, total, passed, firstPass,
                total == 0 ? 0 : round2(passed * 100.0 / total),
                total == 0 ? 0 : round2(firstPass * 100.0 / total),
                total == 0 ? 0 : round2((double) totalAttempts / total),
                total == 0 ? 0 : Math.round((double) totalLatency / total),
                totalPromptTokens, totalCompletionTokens, deviationCount,
                LocalDateTime.now(), results);
        try {
            EvalRun run = new EvalRun();
            run.setProvider(provider);
            run.setModel(usedModel);
            run.setResultJson(objectMapper.writeValueAsString(report));
            run.setCreatedAt(LocalDateTime.now());
            evalRunMapper.insert(run);
        } catch (Exception e) {
            log.warn("评测结果保存失败：{}", e.getMessage());
        }
        return report;
    }

    private String auditStatus(GeneratedRecipe recipe, Integer servings) {
        try {
            List<IngredientView> views = new ArrayList<>();
            if (recipe.ingredients() != null) {
                for (GeneratedIngredient item : recipe.ingredients()) {
                    views.add(new IngredientView(null, item.name(), item.amount(), item.unit(), item.note()));
                }
            }
            Integer calories = recipe.nutrition() == null ? null : recipe.nutrition().caloriesPerServing();
            NutritionAudit audit = nutritionAuditService.audit(views,
                    servings == null || servings <= 0 ? 2 : servings, calories);
            return audit.status();
        } catch (Exception e) {
            return null;
        }
    }

    private GenerationRequest toRequest(EvalTask task) {
        return new GenerationRequest(task.idea(), List.of(), task.cuisine(), task.taste(), task.difficulty(),
                task.servings(), task.maxCalories(), task.maxMinutes(), task.mealType(),
                task.dietary(), task.avoid(), null, "zh");
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
