package com.recipeai.common;

import java.util.List;
import java.util.Locale;

/** 食材分类、常备调料判断与单位归一，用于购物清单与冰箱匹配。 */
public final class IngredientCategory {

    public static final String VEGETABLE = "蔬菜水果";
    public static final String MEAT_EGG = "肉蛋";
    public static final String SEAFOOD = "水产";
    public static final String DAIRY = "乳制品";
    public static final String STAPLE = "主食";
    public static final String DRIED = "干货";
    public static final String SEASONING = "调味料";
    public static final String OTHER = "其他";

    public static final List<String> ORDER = List.of(
            VEGETABLE, MEAT_EGG, SEAFOOD, DAIRY, STAPLE, DRIED, SEASONING, OTHER);

    private static final List<String> WATER_WORDS = List.of(
            "清水", "热水", "温水", "冷水", "凉白开", "饮用水", "冰块");

    private static final List<String> DAIRY_WORDS = List.of(
            "牛奶", "酸奶", "奶酪", "芝士", "黄油", "奶油", "炼乳", "奶粉", "乳酪", "芝士片");

    private static final List<String> SEASONING_WORDS = List.of(
            "盐", "糖", "油", "酱", "醋", "生抽", "老抽", "酱油", "豉油", "料酒", "淀粉", "花椒", "胡椒", "八角", "桂皮", "香叶",
            "孜然", "芝麻", "蜂蜜", "沙拉酱", "蚝油", "味精", "鸡精", "小苏打", "泡打粉", "咖喱",
            "芥末", "腐乳", "豆豉", "肉桂", "丁香", "草果", "辣椒粉", "辣椒面", "辣椒油", "五香粉",
            "干辣椒", "辣椒", "泡椒", "剁椒", "小米辣", "朝天椒", "鱼露", "味噌");

    private static final List<String> MEAT_EGG_WORDS = List.of(
            "猪", "牛腩", "牛肉", "牛排", "牛腱", "肥牛", "牛里脊", "牛尾", "牛筋", "羊肉", "羊排",
            "鸡", "鸭", "鹅", "肉", "排骨", "培根", "火腿", "香肠", "腊肉", "腊肠", "午餐肉", "叉烧", "蛋");

    private static final List<String> SEAFOOD_WORDS = List.of(
            "鱼", "虾", "蟹", "贝", "蛤", "蚝", "蛎", "蚵", "鱿鱼", "章鱼", "海参", "螺", "海带", "紫菜");

    private static final List<String> STAPLE_WORDS = List.of(
            "米饭", "面条", "挂面", "拉面", "吐司", "面包", "燕麦", "小米", "粉丝", "馒头",
            "饺子皮", "馄饨皮", "年糕", "米线", "河粉", "意面", "乌冬", "披萨", "饭",
            "面粉", "糯米", "宽面", "粉条", "地瓜粉");

    private static final List<String> DRIED_WORDS = List.of(
            "木耳", "枸杞", "红枣", "银耳", "莲子", "百合", "桂圆", "干香菇", "干辣椒", "干贝", "瑶柱",
            "笋干", "干笋", "梅干菜", "腐竹");

    private static final List<String> PRODUCE_WORDS = List.of(
            "番茄", "西红柿", "土豆", "黄瓜", "胡萝卜", "洋葱", "青椒", "辣椒", "茄子", "西兰花", "西蓝花",
            "上海青", "青菜", "生菜", "香菇", "蘑菇", "蒜", "姜", "葱", "南瓜", "玉米", "青豆", "香蕉",
            "草莓", "柠檬", "白菜", "菠菜", "芹菜", "香菜", "豆芽", "冬瓜", "丝瓜", "苦瓜", "西葫芦",
            "山药", "莲藕", "红薯", "芋头", "梨", "苹果", "橙子", "蓝莓", "牛油果", "毛豆", "鹰嘴豆",
            "蒜苗", "豆腐", "豆皮", "豆干", "花生", "坚果", "核桃", "腰果", "杏仁", "荸荠",
            "草菇", "口蘑", "金针菇", "韭菜", "青柠");

    /* 英文食材分类关键词：英文模式下真实模型输出的食材名也能正确归类。 */
    private static final List<String> WATER_EN = List.of(
            "water", "hot water", "warm water", "cold water", "ice water", "drinking water", "ice");
    private static final List<String> DAIRY_EN = List.of(
            "milk", "cheese", "butter", "cream", "yogurt", "yoghurt", "buttermilk", "mascarpone",
            "mozzarella", "parmesan", "ricotta", "dairy");
    private static final List<String> SEASONING_EN = List.of(
            "salt", "sugar", "white sugar", "brown sugar", "rock sugar", "oil", "olive oil", "cooking oil",
            "vegetable oil", "sesame oil", "soy sauce", "light soy sauce", "dark soy sauce", "fish sauce",
            "oyster sauce", "vinegar", "white vinegar", "black vinegar", "rice vinegar", "cooking wine",
            "rice wine", "starch", "cornstarch", "corn starch", "potato starch", "sweet potato starch",
            "pepper", "black pepper", "white pepper", "sichuan pepper", "peppercorn", "star anise",
            "sesame", "sesame seeds", "honey", "ketchup", "tomato paste", "mayonnaise", "miso", "curry",
            "cinnamon", "clove", "cloves", "cumin", "chili powder", "chili flakes", "dried chili",
            "doubanjiang", "chili bean paste", "gochujang", "oyster sauce", "salad dressing", "starch slurry");
    private static final List<String> STAPLE_EN = List.of(
            "salt", "sugar", "white sugar", "brown sugar", "rock sugar", "oil", "olive oil", "cooking oil",
            "vegetable oil", "sesame oil", "soy sauce", "light soy sauce", "dark soy sauce", "oyster sauce",
            "vinegar", "white vinegar", "black vinegar", "rice vinegar", "cooking wine", "rice wine",
            "starch", "cornstarch", "potato starch", "sweet potato starch", "pepper", "black pepper",
            "white pepper", "sichuan pepper", "star anise", "honey", "sesame", "sesame seeds", "salt",
            "chili flakes", "chili powder", "ketchup", "dried chili");
    private static final List<String> MEAT_EGG_EN = List.of(
            "pork", "beef", "chicken", "lamb", "mutton", "duck", "turkey", "bacon", "ham", "sausage",
            "egg", "eggs", "meat", "steak", "minced meat", "poultry", "quail eggs", "quail egg", "egg white",
            "egg yolk");
    private static final List<String> SEAFOOD_EN = List.of(
            "fish", "shrimp", "prawn", "prawns", "crab", "oyster", "oysters", "clam", "clams", "mussel",
            "mussels", "squid", "octopus", "scallop", "scallops", "salmon", "tuna", "cod", "sea bass",
            "bass", "sardine", "mackerel", "anchovy", "lobster");
    private static final List<String> DRIED_EN = List.of(
            "dried", "wood ear", "goji", "goji berries", "dried mushrooms", "dried shrimp");
    private static final List<String> STAPLE_FOOD_EN = List.of(
            "rice", "noodle", "noodles", "flour", "bread", "toast", "oats", "oatmeal", "pasta",
            "spaghetti", "vermicelli", "rice noodles", "millet", "couscous", "quinoa", "quail eggs",
            "wheat toast");
    private static final List<String> PRODUCE_EN = List.of(
            "tomato", "tomatoes", "potato", "potatoes", "cucumber", "carrot", "carrots", "onion", "onions",
            "garlic", "ginger", "scallion", "scallions", "spring onion", "green onion", "broccoli",
            "pumpkin", "mushroom", "mushrooms", "shiitake", "cilantro", "spinach", "cabbage", "napa cabbage",
            "bok choy", "lettuce", "eggplant", "green pepper", "bell pepper", "chili", "chili pepper",
            "corn", "corn kernels", "green peas", "peas", "banana", "strawberry", "strawberries", "lemon",
            "lime", "avocado", "bean sprouts", "chives", "leek", "zucchini", "cauliflower", "celery",
            "green beans", "herbs", "parsley", "basil", "orange", "apple", "mango", "pineapple");

    private IngredientCategory() {
    }

    public static String cleanName(String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", "");
    }

    public static boolean isWater(String raw) {
        String name = cleanName(raw);
        if (name.isEmpty()) {
            return false;
        }
        if (WATER_WORDS.contains(name) || name.equals("水")) {
            return true;
        }
        if (inEnList(enKey(raw), WATER_EN)) {
            return true;
        }
        return name.startsWith("清水") || name.startsWith("热水") || name.startsWith("温水")
                || name.startsWith("冷水") || name.startsWith("饮用水");
    }

    public static boolean isSeasoning(String raw) {
        String name = cleanName(raw);
        if (name.isEmpty()) {
            return false;
        }
        if (name.contains("牛油果")) {
            return false;
        }
        if (inEnList(enKey(raw), SEASONING_EN)) {
            return true;
        }
        for (String word : SEASONING_WORDS) {
            if (name.contains(word)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPantry(String raw) {
        return isSeasoning(raw) || isWater(raw);
    }

    /** 居家常备、通常无需专门采购的基础调料（盐、油、酱油、醋、糖、淀粉与基础香料）。 */
    private static final List<String> PANTRY_STAPLE_WORDS = List.of(
            "盐", "食用油", "橄榄油", "香油", "生抽", "老抽", "酱油", "豉油", "醋", "料酒",
            "白糖", "白砂糖", "冰糖", "淀粉", "胡椒粉", "黑胡椒", "花椒", "八角", "桂皮", "香叶",
            "干辣椒", "鸡精", "味精");

    public static boolean isStaple(String raw) {
        String name = cleanName(raw);
        if (name.isEmpty() || isWater(name) || isWater(raw)) {
            return false;
        }
        if (inEnList(enKey(raw), STAPLE_EN)) {
            return true;
        }
        for (String word : PANTRY_STAPLE_WORDS) {
            if (name.contains(word)) {
                return true;
            }
        }
        return false;
    }

    public static String categoryOf(String raw) {
        String name = cleanName(raw);
        if (name.isEmpty() || isWater(raw)) {
            return OTHER;
        }
        String key = enKey(raw);
        if (key.contains("coconut milk") || key.contains("almond milk") || key.contains("soy milk")
                || key.contains("oat milk") || key.contains("coconut cream")) {
            key = key.replaceAll("(coconut|almond|soy|oat)\\s+(milk|cream)", " ");
        }
        if (containsAny(name, DAIRY_WORDS) || (inEnList(key, DAIRY_EN) && !key.isBlank())) {
            return DAIRY;
        }
        if (isSeasoning(raw)) {
            return SEASONING;
        }
        if (containsAny(name, MEAT_EGG_WORDS) || inEnList(key, MEAT_EGG_EN)) {
            return MEAT_EGG;
        }
        if (containsAny(name, SEAFOOD_WORDS) || inEnList(key, SEAFOOD_EN)) {
            return SEAFOOD;
        }
        if (containsAny(name, DRIED_WORDS) || inEnList(key, DRIED_EN)) {
            return DRIED;
        }
        if (containsAny(name, STAPLE_WORDS) || inEnList(key, STAPLE_FOOD_EN)) {
            return STAPLE;
        }
        if (containsAny(name, PRODUCE_WORDS) || inEnList(key, PRODUCE_EN)) {
            return VEGETABLE;
        }
        return OTHER;
    }

    public static String normalizeUnit(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String unit = raw.trim().toLowerCase(Locale.ROOT);
        if (unit.equals("克") || unit.equals("g")) {
            return "g";
        }
        if (unit.equals("千克") || unit.equals("公斤") || unit.equals("kg")) {
            return "kg";
        }
        if (unit.equals("毫升") || unit.equals("ml")) {
            return "ml";
        }
        if (unit.equals("升") || unit.equals("l")) {
            return "L";
        }
        if (unit.equals("少许") || unit.equals("若干") || unit.equals("适量")) {
            return "适量";
        }
        if (unit.equals("汤匙") || unit.equals("汤勺") || unit.equals("大勺")) {
            return "勺";
        }
        return switch (unit) {
            case "gram", "grams" -> "g";
            case "kilogram", "kilograms" -> "kg";
            case "milliliter", "milliliters", "millilitre", "millilitres" -> "ml";
            case "liter", "liters", "litre", "litres" -> "L";
            case "to taste", "as needed", "some", "pinch", "dash" -> "适量";
            case "tablespoon", "tablespoons", "tbsp" -> "勺";
            case "teaspoon", "teaspoons", "tsp" -> "茶匙";
            case "cup", "cups" -> "杯";
            case "bowl", "bowls" -> "碗";
            case "piece", "pieces", "pc", "pcs", "whole", "unit", "units" -> "个";
            case "clove", "cloves" -> "瓣";
            case "slice", "slices" -> "片";
            case "stalk", "stalks" -> "根";
            case "head", "heads" -> "头";
            case "bunch", "bunches", "handful", "handfuls" -> "把";
            case "can", "cans" -> "罐";
            default -> raw.trim();
        };
    }

    private static String enKey(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ").replaceAll("\\s+", " ").trim();
    }

    private static boolean inEnList(String key, List<String> words) {
        if (key == null || key.isBlank()) {
            return false;
        }
        String padded = " " + key + " ";
        for (String word : words) {
            if (padded.contains(" " + word + " ")) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAny(String name, List<String> words) {
        for (String word : words) {
            if (name.contains(word)) {
                return true;
            }
        }
        return false;
    }
}
