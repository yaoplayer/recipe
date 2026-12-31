package com.recipeai.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GenerationRequest;
import com.recipeai.llm.LlmClient;
import com.recipeai.llm.LlmException;
import com.recipeai.llm.LlmRequest;
import com.recipeai.llm.LlmResponse;
import com.recipeai.llm.MockRecipeComposer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 测试用脚本模型：第 1 次故意返回一份“份数不对且出现忌口食材”的菜谱，
 * 第 2 次返回离线模拟器的合格结果，用来验证 GenerationService 的修复重试闭环。
 */
public class ScriptedLlmClient implements LlmClient {

    private final ObjectMapper objectMapper;
    private final MockRecipeComposer composer;
    private final AtomicInteger calls = new AtomicInteger();
    private final List<LlmRequest> requests = new CopyOnWriteArrayList<>();

    public ScriptedLlmClient(ObjectMapper objectMapper, MockRecipeComposer composer) {
        this.objectMapper = objectMapper;
        this.composer = composer;
    }

    public void reset() {
        calls.set(0);
        requests.clear();
    }

    public int callCount() {
        return calls.get();
    }

    public List<LlmRequest> requests() {
        return requests;
    }

    @Override
    public LlmResponse chat(LlmRequest request) {
        int call = calls.incrementAndGet();
        requests.add(request);
        try {
            GenerationRequest generation = request.generation();
            GeneratedRecipe good = composer.compose(generation);
            if (call == 1) {
                ObjectNode node = (ObjectNode) objectMapper.readTree(objectMapper.writeValueAsString(good));
                int expectedServings = generation.servings() == null ? 2 : generation.servings();
                node.put("servings", expectedServings + 2);
                node.put("title", "花生" + node.path("title").asText());
                return new LlmResponse(objectMapper.writeValueAsString(node), "scripted-chef", 11, 7);
            }
            return new LlmResponse(objectMapper.writeValueAsString(good), "scripted-chef", 13, 9);
        } catch (Exception e) {
            throw new LlmException("脚本模型序列化失败", e);
        }
    }

    @Override
    public String provider() {
        return "scripted-test";
    }
}
