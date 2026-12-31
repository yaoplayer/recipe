package com.recipeai.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.dto.recipe.RecipeDetail;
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
 * 动态内容英译：把数据库里的中文菜名/简介交给大模型批量翻译，
 * 结果缓存（Redis + 进程内存），供英文界面动态注入 i18n 词典。
 * 新生成的菜谱会在下一次请求时增量补翻，已翻译内容不会重复消耗 Token。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TranslationService {

    private static final String CACHE_KEY = "i18n:recipes-en";
    private static final Duration CACHE_TTL = Duration.ofDays(30);
    private static final int BATCH_SIZE = 40;

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final RecipeService recipeService;
    private final CacheService cacheService;

    /** 进程内兜底缓存：Redis 不可用时仍然有效。 */
    private final Map<String, String> memoryCache = new ConcurrentHashMap<>();

    /** 英文内容映射：中文原文 -> 英文译文。 */
    public Map<String, String> recipeContentEn() {
        // mock 模式没有真实翻译能力，直接返回当前缓存（可能为空），避免无意义调用
        if ("mock".equals(llmClient.provider())) {
            Map<String, String> cached = readCache();
            log.info("翻译服务：mock 模式，返回缓存 {} 条", cached.size());
            return cached;
        }
        Map<String, String> merged = new LinkedHashMap<>(readCache());
        Map<String, String> pending = new LinkedHashMap<>();
        for (RecipeDetail detail : recipeService.listAllDetails(null)) {
            collectPending(merged, pending, detail.title());
            collectPending(merged, pending, detail.summary());
        }
        if (!pending.isEmpty()) {
            log.info("翻译服务：发现 {} 条未翻译内容，开始批量英译", pending.size());
            List<String> pendingKeys = new ArrayList<>(pending.keySet());
            for (int from = 0; from < pendingKeys.size(); from += BATCH_SIZE) {
                List<String> batch = pendingKeys.subList(from, Math.min(from + BATCH_SIZE, pendingKeys.size()));
                try {
                    Map<String, String> translated = translateBatch(batch);
                    merged.putAll(translated);
                    memoryCache.putAll(translated);
                    cacheService.put(CACHE_KEY, objectMapper.writeValueAsString(merged), CACHE_TTL);
                    log.info("翻译服务：本批 {} 条完成，累计 {}", translated.size(), merged.size());
                } catch (Exception e) {
                    log.warn("翻译服务：批量英译失败（{} 条），跳过本批", batch.size(), e);
                }
            }
        }
        memoryCache.putAll(merged);
        return merged;
    }

    private Map<String, String> readCache() {
        Map<String, String> merged = new LinkedHashMap<>(memoryCache);
        String cached = cacheService.get(CACHE_KEY);
        if (cached != null) {
            try {
                merged.putAll(objectMapper.readValue(cached, new TypeReference<Map<String, String>>() { }));
            } catch (Exception e) {
                log.warn("翻译服务：缓存解析失败，忽略", e);
            }
        }
        return merged;
    }

    private void collectPending(Map<String, String> merged, Map<String, String> pending, String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        String trimmed = text.trim();
        if (!trimmed.matches(".*[\\u4e00-\\u9fff].*")) {
            return; // 已是英文或不含中文
        }
        if (trimmed.length() > 240) {
            return; // 超长文本（正文/步骤）不进词典
        }
        if (merged.containsKey(trimmed) || pending.containsKey(trimmed)) {
            return;
        }
        pending.put(trimmed, "");
    }

    /** 一次调用批量翻译一批中文片段，返回 中文 -> 英文 映射。 */
    private Map<String, String> translateBatch(List<String> batch) throws Exception {
        List<Map<String, String>> items = new ArrayList<>();
        Map<String, String> indexToKey = new LinkedHashMap<>();
        int i = 0;
        for (String key : batch) {
            String id = "k" + (i++);
            indexToKey.put(id, key);
            items.add(Map.of("id", id, "text", key));
        }
        String input = objectMapper.writeValueAsString(Map.of("items", items));
        List<LlmMessage> messages = List.of(
                new LlmMessage("system", "你是菜谱中译英翻译器。输入 JSON 的 items 数组，把每条 text 的中文菜谱标题或简介翻译成地道、简洁的英文，保持烹饪语境与原有的句末标点风格。只输出 JSON：{\"translations\":[{\"id\":\"原id\",\"en\":\"译文\"}]}，不要输出任何解释或代码块。"),
                new LlmMessage("user", input));
        LlmResponse response = llmClient.chat(new LlmRequest(messages, 0.2, 4000, false, null));
        String content = response.content() == null ? "" : response.content();
        String json = content.replaceAll("(?s).*?(\\{.*\\}).*", "$1");
        JsonNode root = objectMapper.readTree(json);
        Map<String, String> out = new LinkedHashMap<>();
        for (JsonNode node : root.path("translations")) {
            String id = node.path("id").asText();
            String en = node.path("en").asText();
            String key = indexToKey.get(id);
            if (key != null && !en.isBlank()) {
                out.put(key, en);
            }
        }
        return out;
    }
}
