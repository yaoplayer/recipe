package com.recipeai.common;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class RecipeUtils {

    private RecipeUtils() {
    }

    public static String normalizeDifficulty(String raw) {
        if (raw == null || raw.isBlank()) {
            return "中等";
        }
        String value = raw.trim();
        if (containsAny(value, "简单", "容易", "新手", "入门", "快手")) {
            return "简单";
        }
        if (containsAny(value, "进阶", "困难", "较难", "高级", "大师", "挑战")) {
            return "进阶";
        }
        return "中等";
    }

    public static boolean isDifficultySpecified(String raw) {
        return raw != null && !raw.isBlank() && !"不限".equals(raw.trim()) && !"随机".equals(raw.trim());
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    public static List<String> splitTags(String tags) {
        List<String> result = new ArrayList<>();
        if (tags == null || tags.isBlank()) {
            return result;
        }
        for (String tag : tags.split(",")) {
            String trimmed = tag.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    public static String joinTags(List<String> tags) {
        if (tags == null) {
            return "";
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String tag : tags) {
            if (tag == null) {
                continue;
            }
            String value = tag.trim().replace(",", "").replace("，", "");
            if (!value.isEmpty()) {
                cleaned.add(value.length() > 20 ? value.substring(0, 20) : value);
            }
            if (cleaned.size() >= 10) {
                break;
            }
        }
        return String.join(",", cleaned);
    }

    public static List<String> splitTips(String tips) {
        List<String> result = new ArrayList<>();
        if (tips == null || tips.isBlank()) {
            return result;
        }
        for (String line : tips.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    public static String joinTips(List<String> tips) {
        if (tips == null) {
            return "";
        }
        List<String> cleaned = new ArrayList<>();
        for (String tip : tips) {
            if (tip == null) {
                continue;
            }
            String value = tip.replaceAll("[\\r\\n]+", " ").trim();
            if (!value.isEmpty()) {
                cleaned.add(value.length() > 300 ? value.substring(0, 300) : value);
            }
            if (cleaned.size() >= 10) {
                break;
            }
        }
        return String.join("\n", cleaned);
    }

    public static String cleanText(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replaceAll("[\\p{Cntrl}&&[^\\n\\r\\t]]", " ").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        return cleaned.length() > maxLength ? cleaned.substring(0, maxLength) : cleaned;
    }

    public static int nvl(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }
}
