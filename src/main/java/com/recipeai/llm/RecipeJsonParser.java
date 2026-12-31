package com.recipeai.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.dto.generation.GeneratedIngredient;
import com.recipeai.dto.generation.GeneratedNutrition;
import com.recipeai.dto.generation.GeneratedRecipe;
import com.recipeai.dto.generation.GeneratedStep;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 把大模型返回的文本解析为 GeneratedRecipe。
 *
 * <p>尽力兼容常见的“不听话”输出：Markdown 代码块包裹、JSON 前后有解释文字、
 * 把数字写成 “10分钟” 或 “约 320 kcal”、用量写成 “2个” 或 “适量” 等。</p>
 */
@Component
@RequiredArgsConstructor
public class RecipeJsonParser {

    private static final Pattern NUMBER_IN_TEXT = Pattern.compile("-?\\d+(?:\\.\\d+)?");
    private static final Pattern AMOUNT_WITH_UNIT = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s*(.*)$");

    private final ObjectMapper objectMapper;

    public GeneratedRecipe parse(String content) {
        String json = extractJson(content);
        JsonNode root;
        try {
            root = objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new RecipeFormatException("返回内容不是合法 JSON：" + shorten(e.getOriginalMessage(), 160));
        }
        if (root == null || !root.isObject()) {
            throw new RecipeFormatException("返回内容的最外层必须是 JSON 对象");
        }
        return new GeneratedRecipe(
                text(root, "title"),
                text(root, "summary"),
                text(root, "cuisine"),
                text(root, "difficulty"),
                toInteger(root.get("prepMinutes"), "prepMinutes"),
                toInteger(root.get("cookMinutes"), "cookMinutes"),
                toInteger(root.get("servings"), "servings"),
                stringList(root.get("tags")),
                parseIngredients(root.get("ingredients")),
                parseSteps(root.get("steps")),
                stringList(root.get("tips")),
                parseNutrition(root.get("nutrition"), root)
        );
    }

    private String extractJson(String content) {
        if (content == null || content.isBlank()) {
            throw new RecipeFormatException("大模型返回内容为空");
        }
        String text = content.trim();
        text = text.replaceAll("(?s)^```[a-zA-Z0-9_-]*\\s*", "");
        text = text.replaceAll("(?s)\\s*```$", "").trim();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new RecipeFormatException("返回内容中没有找到 JSON 对象");
        }
        return text.substring(start, end + 1);
    }

    private List<GeneratedIngredient> parseIngredients(JsonNode node) {
        if (node == null || node.isNull() || !node.isArray()) {
            throw new RecipeFormatException("缺少 ingredients 数组");
        }
        List<GeneratedIngredient> result = new ArrayList<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode item = node.get(i);
            if (!item.isObject()) {
                throw new RecipeFormatException("ingredients[" + i + "] 应为对象");
            }
            String name = text(item, "name");
            AmountUnit amountUnit = parseAmount(item.get("amount"), text(item, "unit"));
            result.add(new GeneratedIngredient(name, amountUnit.amount(), amountUnit.unit(), text(item, "note")));
        }
        return result;
    }

    private AmountUnit parseAmount(JsonNode node, String explicitUnit) {
        BigDecimal amount = null;
        String unit = explicitUnit;
        if (node != null && !node.isNull()) {
            if (node.isNumber()) {
                amount = node.decimalValue();
            } else if (node.isTextual()) {
                String raw = node.asText().trim();
                if (raw.isEmpty()) {
                    // 保持 amount 为空
                } else if (raw.matches("^\\d+(?:\\.\\d+)?$")) {
                    amount = new BigDecimal(raw);
                } else {
                    Matcher matcher = AMOUNT_WITH_UNIT.matcher(raw);
                    if (matcher.matches()) {
                        amount = new BigDecimal(matcher.group(1));
                        String suffix = matcher.group(2).trim();
                        if ((unit == null || unit.isBlank()) && !suffix.isEmpty()) {
                            unit = suffix;
                        }
                    } else if (raw.contains("适量") || raw.contains("少许") || raw.contains("若干")) {
                        if (unit == null || unit.isBlank()) {
                            unit = "适量";
                        }
                    }
                }
            } else if (node.isObject()) {
                JsonNode innerAmount = firstPresent(node, "value", "amount", "quantity");
                JsonNode innerUnit = node.get("unit");
                if (innerUnit != null && innerUnit.isTextual() && (unit == null || unit.isBlank())) {
                    unit = innerUnit.asText();
                }
                AmountUnit inner = parseAmount(innerAmount, unit);
                amount = inner.amount();
                unit = inner.unit();
            } else {
                throw new RecipeFormatException("食材用量 amount 的格式不正确");
            }
        }
        if ((unit == null || unit.isBlank()) && amount == null) {
            unit = "适量";
        }
        return new AmountUnit(amount, unit);
    }

    private List<GeneratedStep> parseSteps(JsonNode node) {
        if (node == null || node.isNull() || !node.isArray()) {
            throw new RecipeFormatException("缺少 steps 数组");
        }
        List<GeneratedStep> result = new ArrayList<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode item = node.get(i);
            if (item.isTextual()) {
                result.add(new GeneratedStep(item.asText().trim(), null));
                continue;
            }
            if (!item.isObject()) {
                throw new RecipeFormatException("steps[" + i + "] 应为对象或文本");
            }
            String action = firstText(item, "action", "description", "content", "text");
            if (action == null || action.isBlank()) {
                throw new RecipeFormatException("steps[" + i + "].action 不能为空");
            }
            result.add(new GeneratedStep(action, toInteger(item.get("durationMinutes"), "steps[" + i + "].durationMinutes")));
        }
        return result;
    }

    private GeneratedNutrition parseNutrition(JsonNode nutrition, JsonNode root) {
        JsonNode n = nutrition != null && nutrition.isObject() ? nutrition : root;
        Integer calories = toInteger(firstPresent(n, "caloriesPerServing", "calories", "kcal", "caloriesKcal"),
                "nutrition.caloriesPerServing");
        BigDecimal protein = toDecimal(firstPresent(n, "proteinPerServing", "protein", "proteinGrams"),
                "nutrition.proteinPerServing");
        BigDecimal fat = toDecimal(firstPresent(n, "fatPerServing", "fat", "fatGrams"), "nutrition.fatPerServing");
        BigDecimal carbs = toDecimal(firstPresent(n, "carbsPerServing", "carbs", "carbohydrates", "carbohydrate"),
                "nutrition.carbsPerServing");
        return new GeneratedNutrition(calories, protein, fat, carbs);
    }

    private List<String> stringList(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (node == null || node.isNull()) {
            return result;
        }
        if (node.isTextual()) {
            String value = node.asText().trim();
            if (!value.isEmpty()) {
                result.add(value);
            }
            return result;
        }
        if (!node.isArray()) {
            return result;
        }
        for (JsonNode item : node) {
            if (item == null || item.isNull()) {
                continue;
            }
            if (item.isValueNode()) {
                String value = item.asText().trim();
                if (!value.isEmpty()) {
                    result.add(value);
                }
            }
        }
        return result;
    }

    private String text(JsonNode parent, String field) {
        JsonNode node = parent.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isTextual()) {
            String value = node.asText().trim();
            return value.isEmpty() ? null : value;
        }
        if (node.isNumber() || node.isBoolean()) {
            return node.asText();
        }
        return null;
    }

    private String firstText(JsonNode parent, String... fields) {
        for (String field : fields) {
            String value = text(parent, field);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private JsonNode firstPresent(JsonNode parent, String... fields) {
        for (String field : fields) {
            JsonNode node = parent.get(field);
            if (node != null && !node.isNull() && !node.isMissingNode()) {
                return node;
            }
        }
        return null;
    }

    private Integer toInteger(JsonNode node, String field) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.asInt();
        }
        if (node.isTextual()) {
            Matcher matcher = NUMBER_IN_TEXT.matcher(node.asText());
            if (matcher.find()) {
                try {
                    return new BigDecimal(matcher.group()).intValue();
                } catch (NumberFormatException ignored) {
                    // 交给下方统一抛出
                }
            }
        }
        throw new RecipeFormatException("字段 " + field + " 应为整数，实际为：" + shorten(node.asText(), 30));
    }

    private BigDecimal toDecimal(JsonNode node, String field) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        if (node.isTextual()) {
            Matcher matcher = NUMBER_IN_TEXT.matcher(node.asText());
            if (matcher.find()) {
                return new BigDecimal(matcher.group());
            }
        }
        throw new RecipeFormatException("字段 " + field + " 应为数字，实际为：" + shorten(node.asText(), 30));
    }

    private String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        String singleLine = text.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= max ? singleLine : singleLine.substring(0, max) + "…";
    }

    private record AmountUnit(BigDecimal amount, String unit) {
    }
}
