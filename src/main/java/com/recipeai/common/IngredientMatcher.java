package com.recipeai.common;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 常见食材别名归一，让“西红柿”能与“番茄”、“马铃薯”能与“土豆”匹配。 */
public final class IngredientMatcher {

    private static final Map<String, String> ALIAS = new HashMap<>();

    static {
        group("番茄", "番茄", "西红柿", "洋柿子");
        group("土豆", "土豆", "马铃薯", "洋芋");
        group("牛肉", "牛肉", "牛腩", "牛排", "牛腱", "肥牛", "牛里脊", "牛尾", "牛筋");
        group("鸡肉", "鸡肉", "鸡胸肉", "鸡胸", "鸡腿肉", "鸡腿", "鸡翅中", "鸡翅", "鸡翅根", "鸡", "火鸡");
        group("猪肉", "猪肉", "猪里脊", "猪里脊肉", "五花肉", "里脊肉", "猪排", "猪蹄", "排骨", "肉末", "肉馅");
        group("鸡蛋", "鸡蛋", "蛋", "土鸡蛋", "鸡子", "鸡蛋液");
        group("虾", "虾", "虾仁", "基围虾", "大虾", "明虾", "鲜虾", "对虾");
        group("豆腐", "豆腐", "嫩豆腐", "北豆腐", "老豆腐", "内酯豆腐", "南豆腐");
        group("青菜", "青菜", "上海青", "油菜", "小油菜", "小白菜");
        group("葱", "葱", "小葱", "香葱", "大葱");
        group("蒜", "蒜", "大蒜", "蒜头", "蒜瓣", "蒜米");
        group("姜", "姜", "生姜", "老姜");
        group("花生", "花生", "花生米", "熟花生米", "花生仁");
        group("香菇", "香菇", "鲜香菇", "干香菇");
        group("醋", "醋", "香醋", "白醋", "陈醋", "米醋");
        group("酱油", "酱油", "生抽", "老抽", "蒸鱼豉油");
        group("红薯", "红薯", "地瓜", "番薯");
        group("青椒", "青椒", "尖椒", "柿子椒");
        group("香菜", "香菜", "芫荽");
        group("包菜", "包菜", "卷心菜", "圆白菜", "甘蓝");
        group("玉米", "玉米", "苞米", "玉米粒");
        group("豆芽", "豆芽", "绿豆芽", "黄豆芽");
    }

    private IngredientMatcher() {
    }

    private static void group(String canonical, String... names) {
        for (String name : names) {
            ALIAS.put(name.toLowerCase(Locale.ROOT), canonical);
        }
    }

    public static String canonical(String raw) {
        if (raw == null) {
            return "";
        }
        String name = raw.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        if (name.isEmpty()) {
            return "";
        }
        String mapped = ALIAS.get(name);
        return mapped == null ? name : mapped;
    }

    /** 用户食材与菜谱食材是否可视为同一种（含别名和包含关系）。 */
    public static boolean matches(String userIngredient, String recipeIngredient) {
        String a = canonical(userIngredient);
        String b = canonical(recipeIngredient);
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        return a.equals(b) || b.contains(a) || a.contains(b);
    }

    /** 判断菜谱食材是否被现有食材中的任意一项覆盖。 */
    public static boolean coveredByAny(String recipeIngredient, List<String> userIngredients) {
        if (userIngredients == null) {
            return false;
        }
        for (String userIngredient : userIngredients) {
            if (matches(userIngredient, recipeIngredient)) {
                return true;
            }
        }
        return false;
    }
}
