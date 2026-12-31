package com.recipeai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.common.BusinessException;
import com.recipeai.common.PageResult;
import com.recipeai.config.LlmProperties;
import com.recipeai.domain.GenerationRecord;
import com.recipeai.domain.PromptTemplate;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GenerationOutcome;
import com.recipeai.dto.generation.GenerationRecordView;
import com.recipeai.dto.generation.GenerationRequest;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.llm.LlmClient;
import com.recipeai.llm.LlmException;
import com.recipeai.llm.LlmMessage;
import com.recipeai.llm.MockLlmClient;
import com.recipeai.llm.LlmRequest;
import com.recipeai.llm.LlmResponse;
import com.recipeai.llm.PromptBuilder;
import com.recipeai.llm.RecipeFormatException;
import com.recipeai.llm.RecipeJsonParser;
import com.recipeai.llm.RecipeNormalizer;
import com.recipeai.llm.RecipeValidator;
import com.recipeai.mapper.GenerationRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 菜谱自动化生产流水线：
 * 构建提示词 → 调用大模型 → 解析 JSON → 清洗归一化 → 规则校验 →（失败时带错误信息重试）→ 入库并记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GenerationService {

    private final LlmClient llmClient;
    private final MockLlmClient mockLlmClient;
    private final LlmProperties llmProperties;
    private final PromptBuilder promptBuilder;
    private final PromptService promptService;
    private final RecipeJsonParser recipeJsonParser;
    private final RecipeNormalizer recipeNormalizer;
    private final RecipeValidator recipeValidator;
    private final RecipeService recipeService;
    private final GenerationRecordMapper generationRecordMapper;
    private final ObjectMapper objectMapper;
    private final CacheService cacheService;

    public GenerationOutcome generate(Long userId, GenerationRequest request) {
        // 游客预览固定走本地模拟客户端：无鉴权入口不消耗真实模型额度，防止被刷
        LlmClient client = (userId == null) ? mockLlmClient : llmClient;
        PromptTemplate template = promptService.getActiveEntity();
        List<LlmMessage> messages = promptBuilder.buildMessages(template, request);
        int maxAttempts = Math.max(1, llmProperties.getMaxAttempts());
        double temperature = template.getTemperature() == null
                ? llmProperties.getTemperature() : template.getTemperature().doubleValue();
        int maxTokens = template.getMaxTokens() == null ? llmProperties.getMaxTokens() : template.getMaxTokens();

        int attempts = 0;
        long latencyMs = 0;
        Integer promptTokens = null;
        Integer completionTokens = null;
        String currentModel = null;
        String raw = null;
        String lastError = "生成失败，请稍后重试";

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            attempts = attempt;
            raw = null;
            long callStarted = System.currentTimeMillis();
            LlmResponse response;
            try {
                response = client.chat(new LlmRequest(messages, temperature, maxTokens,
                        llmProperties.isJsonMode(), request));
            } catch (LlmException e) {
                latencyMs += System.currentTimeMillis() - callStarted;
                lastError = truncate(e.getMessage(), 590);
                log.warn("第 {} 次调用大模型失败：{}", attempt, lastError);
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
                errors = recipeValidator.validate(normalized, request);
            } catch (RecipeFormatException e) {
                lastError = truncate(e.getMessage(), 590);
                log.warn("第 {} 次生成结果格式校验失败：{}", attempt, lastError);
                if (attempt < maxAttempts) {
                    messages = promptBuilder.withRepair(messages, raw, List.of(lastError));
                }
                continue;
            }
            if (!errors.isEmpty()) {
                lastError = truncate(String.join("；", errors), 590);
                log.warn("第 {} 次生成结果规则校验失败：{}", attempt, lastError);
                if (attempt < maxAttempts) {
                    messages = promptBuilder.withRepair(messages, raw, errors);
                }
                continue;
            }

            // 游客模式：生成结果仅作预览展示，不写菜谱库、不记生成历史。
            if (userId == null) {
                RecipeDetail preview = recipeService.previewFromGenerated(normalized);
                return new GenerationOutcome(null, "SUCCESS", null, preview, null,
                        client.provider(), currentModel, attempts, latencyMs, promptTokens, completionTokens);
            }
            RecipeDetail recipe = recipeService.createGenerated(userId, normalized, currentModel);
            GenerationRecord record = newRecord(userId, request, template, "SUCCESS", recipe.id(),
                    currentModel, attempts, latencyMs, promptTokens, completionTokens, null, raw);
            generationRecordMapper.insert(record);
            cacheService.bumpVersion("stats:ver");
            return new GenerationOutcome(record.getId(), "SUCCESS", recipe.id(), recipe, null,
                    client.provider(), currentModel, attempts, latencyMs, promptTokens, completionTokens);
        }

        if (userId == null) {
            return new GenerationOutcome(null, "FAILED", null, null, lastError,
                    client.provider(), currentModel, attempts, latencyMs, promptTokens, completionTokens);
        }
        GenerationRecord record = newRecord(userId, request, template, "FAILED", null,
                currentModel, attempts, latencyMs, promptTokens, completionTokens, lastError, raw);
        generationRecordMapper.insert(record);
        cacheService.bumpVersion("stats:ver");
        return new GenerationOutcome(record.getId(), "FAILED", null, null, lastError,
                client.provider(), currentModel, attempts, latencyMs, promptTokens, completionTokens);
    }

    public PageResult<GenerationRecordView> listRecords(Long userId, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = size < 1 ? 10 : Math.min(size, 50);
        long total = generationRecordMapper.countByUser(userId);
        if (total == 0) {
            return PageResult.of(List.of(), 0, safePage, safeSize);
        }
        List<GenerationRecord> rows = generationRecordMapper.findByUser(userId, safeSize, (safePage - 1) * safeSize);
        List<GenerationRecordView> items = new ArrayList<>();
        for (GenerationRecord row : rows) {
            items.add(toView(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    private GenerationRecordView toView(GenerationRecord record) {
        GenerationRequest request = null;
        if (record.getRequestJson() != null) {
            try {
                request = objectMapper.readValue(record.getRequestJson(), GenerationRequest.class);
            } catch (Exception e) {
                log.warn("生成记录 {} 的请求快照无法解析", record.getId());
            }
        }
        return new GenerationRecordView(record.getId(), request, record.getStatus(), record.getRecipeId(),
                record.getRecipeTitle(), record.getProvider(), record.getModel(), record.getPromptVersion(),
                record.getAttempts() == null ? 0 : record.getAttempts(),
                record.getLatencyMs() == null ? 0 : record.getLatencyMs(), record.getPromptTokens(),
                record.getCompletionTokens(), record.getErrorMessage(), record.getCreatedAt());
    }

    private GenerationRecord newRecord(Long userId, GenerationRequest request, PromptTemplate template,
                                       String status, Long recipeId, String model, int attempts, long latencyMs,
                                       Integer promptTokens, Integer completionTokens, String errorMessage,
                                       String raw) {
        GenerationRecord record = new GenerationRecord();
        record.setUserId(userId);
        try {
            record.setRequestJson(objectMapper.writeValueAsString(request));
        } catch (Exception e) {
            record.setRequestJson("{}");
        }
        record.setStatus(status);
        record.setRecipeId(recipeId);
        record.setProvider(llmClient.provider());
        record.setModel(model);
        record.setPromptVersion(template.getVersion());
        record.setAttempts(attempts);
        record.setLatencyMs(latencyMs);
        record.setPromptTokens(promptTokens);
        record.setCompletionTokens(completionTokens);
        record.setErrorMessage(errorMessage);
        record.setRawExcerpt(truncate(raw, 4000));
        record.setCreatedAt(LocalDateTime.now());
        return record;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength) + "…";
    }
}
