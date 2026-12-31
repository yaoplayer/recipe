package com.recipeai.llm;

import com.recipeai.dto.generation.GenerationRequest;
import com.recipeai.service.PromptService;
import com.recipeai.domain.PromptTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class PromptBuilder {

    private final PromptService promptService;

    public PromptTemplate activeTemplate() {
        return promptService.getActiveEntity();
    }

    public List<LlmMessage> buildMessages(PromptTemplate template, GenerationRequest request) {
        String userContent = renderUserPrompt(template.getUserPromptTemplate(), request);
        String systemContent = template.getSystemPrompt() + languageRule(request.lang());
        return List.of(
                new LlmMessage("system", systemContent),
                new LlmMessage("user", userContent)
        );
    }

    /** 英文模式下追加输出语言要求；菜系、难度保持中文标准值以兼容本地筛选与校验。 */
    public static String languageRule(String lang) {
        if (!"en".equalsIgnoreCase(lang)) {
            return "";
        }
        return "\n\n【英文输出要求 / LANGUAGE REQUIREMENT】\n"
                + "The user interface is set to English. Write ALL user-facing text fields in natural English: "
                + "title, summary, ingredient name, ingredient note, step action, tips and tags. "
                + "You may write units in English (g, ml, piece, clove, slice, etc.).\n"
                + "IMPORTANT: cuisine and difficulty MUST remain the exact Chinese standard values used by this app "
                + "(cuisine examples: 家常菜、川菜、粤菜、湘菜、鲁菜、苏菜、浙菜、闽菜、徽菜、东北菜、西北菜、云南菜、日韩料理、东南亚菜、西餐、轻食；"
                + "difficulty examples: 简单、中等、进阶). Do not translate these two fields. Keep all JSON keys unchanged.";
    }

    public String renderUserPrompt(String template, GenerationRequest request) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("idea", safe(request.idea(), "无"));
        values.put("ingredients", joinList(request.ingredients(), "未提供"));
        values.put("cuisine", safe(request.cuisine(), "不限"));
        values.put("taste", safe(request.taste(), "不限"));
        values.put("difficulty", safe(request.difficulty(), "不限（请自行判断）"));
        values.put("servings", String.valueOf(request.servings() == null ? 2 : request.servings()));
        values.put("mealType", safe(request.mealType(), "不限"));
        values.put("maxCalories", request.maxCalories() == null ? "无上限" : request.maxCalories() + " kcal / 份");
        values.put("maxMinutes", request.maxMinutes() == null ? "无上限" : request.maxMinutes() + " 分钟");
        values.put("dietary", joinList(request.dietary(), "无"));
        values.put("avoid", joinList(request.avoid(), "无"));
        values.put("extra", safe(request.extra(), "无"));

        String result = template == null ? "" : template;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return result;
    }

    public List<LlmMessage> withRepair(List<LlmMessage> messages, String previousOutput, List<String> errors) {
        List<LlmMessage> next = new ArrayList<>(messages);
        String assistant = previousOutput == null ? "" : previousOutput.trim();
        if (assistant.length() > 6000) {
            assistant = assistant.substring(0, 6000);
        }
        next.add(new LlmMessage("assistant", assistant));
        String errorText = errors == null || errors.isEmpty() ? "输出不符合 JSON Schema 要求" : String.join("；", errors);
        if (errorText.length() > 800) {
            errorText = errorText.substring(0, 800);
        }
        next.add(new LlmMessage("user",
                "你上一次的输出没有通过系统的格式与约束校验，问题如下：\n" + errorText
                        + "\n\n请逐条修正以上所有问题，重新生成一份完整菜谱。"
                        + "仍然只输出一个合法 JSON 对象，不要使用 Markdown 代码块，不要解释。"
                        + "必须保留用户原有的份数、难度、时长上限、热量上限、忌口与饮食限制。"));
        return next;
    }

    private String joinList(List<String> values, String emptyText) {
        if (values == null) {
            return emptyText;
        }
        List<String> cleaned = new ArrayList<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                cleaned.add(value.trim());
            }
        }
        return cleaned.isEmpty() ? emptyText : String.join("、", cleaned);
    }

    private String safe(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().replaceAll("\\s+", " ");
    }
}
