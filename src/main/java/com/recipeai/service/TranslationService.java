package com.recipeai.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.dto.recipe.IngredientView;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.dto.recipe.StepView;
import com.recipeai.mapper.GenerationRecordMapper;
import com.recipeai.llm.LlmClient;
import com.recipeai.llm.LlmMessage;
import com.recipeai.llm.LlmRequest;
import com.recipeai.llm.LlmResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 动态内容双向翻译：把数据库里的大模型生成内容（中文菜名/简介或英文生成的英文菜名/简介）
 * 批量交给大模型翻译，结果缓存（Redis + 进程内存），供中/英文界面动态注入 i18n 词典。
 * 新生成的菜谱会在下一次请求时增量补翻，已翻译内容不会重复消耗 Token。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TranslationService {

    private static final String CACHE_KEY_EN = "i18n:recipes-en";
    private static final String CACHE_KEY_ZH = "i18n:recipes-zh";
    private static final Duration CACHE_TTL = Duration.ofDays(30);
    private static final int BATCH_SIZE = 40;

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final RecipeService recipeService;
    private final GenerationRecordMapper generationRecordMapper;
    private final CacheService cacheService;

    /** 进程内兜底缓存：Redis 不可用时仍然有效。按方向分开存放。 */
    private final Map<String, Map<String, String>> memoryByDir = new ConcurrentHashMap<>();

    /** 英文内容映射：中文原文 -> 英文译文。 */
    public Map<String, String> recipeContentEn() {
        return recipeContent("en");
    }

    /** 中文内容映射：英文原文 -> 中文译文（英文模式下生成的菜谱，切回中文界面时用）。 */
    public Map<String, String> recipeContentZh() {
        return recipeContent("zh");
    }

    private Map<String, String> recipeContent(String dir) {
        String cacheKey = "zh".equals(dir) ? CACHE_KEY_ZH : CACHE_KEY_EN;
        // mock 模式没有真实翻译能力，直接返回当前缓存（可能为空），避免无意义调用
        if ("mock".equals(llmClient.provider())) {
            Map<String, String> cached = readCache(dir);
            log.info("翻译服务[{}]：mock 模式，返回缓存 {} 条", dir, cached.size());
            return cached;
        }
        Map<String, String> merged = new LinkedHashMap<>(readCache(dir));
        Map<String, String> pending = new LinkedHashMap<>();
        for (RecipeDetail detail : recipeService.listAllDetails(null)) {
            collectPending(merged, pending, detail.title(), dir);
            collectPending(merged, pending, detail.summary(), dir);
            // 详情页数据：标签、小贴士、食材（名称/单位/备注）、步骤做法。
            // 反向（英→中）覆盖全部；正向（中→英）跳过示例菜谱（已有静态词典精翻，避免重复消耗 Token）。
            if (!"zh".equals(dir) && "SEED".equals(detail.source())) {
                continue;
            }
            if (detail.tags() != null) {
                detail.tags().forEach(t -> collectPending(merged, pending, t, dir));
            }
            if (detail.tips() != null) {
                detail.tips().forEach(t -> collectPending(merged, pending, t, dir));
            }
            if (detail.ingredients() != null) {
                for (IngredientView ing : detail.ingredients()) {
                    collectPending(merged, pending, ing.name(), dir);
                    collectPending(merged, pending, ing.unit(), dir);
                    collectPending(merged, pending, ing.note(), dir);
                }
            }
            if (detail.steps() != null) {
                for (StepView step : detail.steps()) {
                    collectPending(merged, pending, step.action(), dir);
                }
            }
        }
        // 生成记录里的“想法”（request_json.idea）也纳入词典：英文想法的记录在中文界面同样译回中文
        try {
            for (String requestJson : generationRecordMapper.selectRequestJsons()) {
                String idea = objectMapper.readTree(requestJson).path("idea").asText("");
                collectPending(merged, pending, idea, dir);
            }
        } catch (Exception e) {
            log.warn("翻译服务[{}]：收集生成记录想法失败，忽略", dir, e);
        }
        if (!pending.isEmpty()) {
            log.info("翻译服务[{}]：发现 {} 条未翻译内容，开始批量处理", dir, pending.size());
            List<String> pendingKeys = new ArrayList<>(pending.keySet());
            for (int from = 0; from < pendingKeys.size(); from += BATCH_SIZE) {
                List<String> batch = pendingKeys.subList(from, Math.min(from + BATCH_SIZE, pendingKeys.size()));
                try {
                    Map<String, String> translated = translateBatch(batch, dir);
                    merged.putAll(translated);
                    memoryByDir.computeIfAbsent(dir, k -> new ConcurrentHashMap<>()).putAll(translated);
                    cacheService.put(cacheKey, objectMapper.writeValueAsString(merged), CACHE_TTL);
                    log.info("翻译服务[{}]：本批 {} 条完成，累计 {}", dir, translated.size(), merged.size());
                } catch (Exception e) {
                    log.warn("翻译服务[{}]：批量翻译失败（{} 条），跳过本批", dir, batch.size(), e);
                }
            }
        }
        memoryByDir.computeIfAbsent(dir, k -> new ConcurrentHashMap<>()).putAll(merged);
        return merged;
    }

    private Map<String, String> readCache(String dir) {
        String cacheKey = "zh".equals(dir) ? CACHE_KEY_ZH : CACHE_KEY_EN;
        Map<String, String> merged = new LinkedHashMap<>(
                memoryByDir.getOrDefault(dir, Map.of()));
        String cached = cacheService.get(cacheKey);
        if (cached != null) {
            try {
                merged.putAll(objectMapper.readValue(cached, new TypeReference<Map<String, String>>() { }));
            } catch (Exception e) {
                log.warn("翻译服务[{}]：缓存解析失败，忽略", dir, e);
            }
        }
        return merged;
    }

    private void collectPending(Map<String, String> merged, Map<String, String> pending, String text, String dir) {
        if (text == null || text.isBlank()) {
            return;
        }
        String trimmed = text.trim();
        boolean hasZh = trimmed.matches(".*[\\u4e00-\\u9fff].*");
        if ("zh".equals(dir)) {
            // 反向：只翻纯英文内容（含拉丁字母、不含中文）——英文模式下生成的菜谱
            if (hasZh || !trimmed.matches(".*[A-Za-z].*")) {
                return;
            }
        } else {
            // 正向：只翻含中文的内容
            if (!hasZh) {
                return;
            }
        }
        // 步骤/备注等整句较长（可达数百字符），放宽上限；超出仍不进词典（正文级长文本不逐句翻译）
        if (trimmed.length() > ("zh".equals(dir) ? 700 : 420)) {
            return;
        }
        if (merged.containsKey(trimmed) || pending.containsKey(trimmed)) {
            return;
        }
        pending.put(trimmed, "");
    }

    /** 一次调用批量翻译一批片段，返回 原文 -> 译文 映射；dir=en 中译英，dir=zh 英译中。 */
    private Map<String, String> translateBatch(List<String> batch, String dir) throws Exception {
        List<Map<String, String>> items = new ArrayList<>();
        Map<String, String> indexToKey = new LinkedHashMap<>();
        int i = 0;
        for (String key : batch) {
            String id = "k" + (i++);
            indexToKey.put(id, key);
            items.add(Map.of("id", id, "text", key));
        }
        String input = objectMapper.writeValueAsString(Map.of("items", items));
        String sysPrompt = "zh".equals(dir)
                ? "你是菜谱英译中翻译器。输入 JSON 的 items 数组，每条 text 是英文菜谱的标题、简介、标签、食材名、食材单位、食材备注或步骤做法等片段之一，请把它翻译成地道、简洁的中文：标题保留菜名风格，食材名/单位用中文厨房常用说法（如 piece→个、clove→瓣、tbsp→汤匙），步骤用自然的连贯中文。只输出 JSON：{\"translations\":[{\"id\":\"原id\",\"t\":\"译文\"}]}，不要输出任何解释或代码块。"
                : "你是菜谱中译英翻译器。输入 JSON 的 items 数组，每条 text 是中文菜谱的标题、简介、标签、食材名、食材单位、食材备注或步骤做法等片段之一，请把它翻译成地道、简洁的英文：标题保留菜名风格，食材名/单位用英文厨房常用说法，步骤用自然的英文祈使句。只输出 JSON：{\"translations\":[{\"id\":\"原id\",\"t\":\"译文\"}]}，不要输出任何解释或代码块。";
        List<LlmMessage> messages = List.of(
                new LlmMessage("system", sysPrompt),
                new LlmMessage("user", input));
        LlmResponse response = llmClient.chat(new LlmRequest(messages, 0.2, 4000, false, null));
        String content = response.content() == null ? "" : response.content();
        String json = content.replaceAll("(?s).*?(\\{.*\\}).*", "$1");
        JsonNode root = objectMapper.readTree(json);
        Map<String, String> out = new LinkedHashMap<>();
        for (JsonNode node : root.path("translations")) {
            String id = node.path("id").asText();
            String t = node.path("t").asText();
            if (t.isBlank()) {
                // 兼容模型输出 en / zh 字段名的情况
                t = node.path("en").asText();
                if (t.isBlank()) t = node.path("zh").asText();
            }
            String key = indexToKey.get(id);
            if (key != null && !t.isBlank()) {
                out.put(key, t);
            }
        }
        return out;
    }
}
