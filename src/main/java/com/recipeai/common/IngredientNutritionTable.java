package com.recipeai.common;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 常见食材营养成分表（每 100 克可食部）与常见份量换算。
 *
 * <p>用于“营养交叉核算”：不依赖大模型，按食材用量独立估算一份菜的热量与三大营养素，
 * 再与模型给出的数值比对。数据为常见食物成分表的近似值，只用于发现明显偏差，不作为医疗依据。</p>
 */
public final class IngredientNutritionTable {

    public record Food(String name, double kcalPer100g, double proteinPer100g,
                       double fatPer100g, double carbsPer100g, Double pieceGrams) {
    }

    private static final String DATA = """
            盐|0|0|0|0|
            食用油|899|0|99.9|0|
            生抽|63|5.6|0.1|10.1|
            料酒|66|0.2|0|5|
            姜|41|1.3|0.6|10.3|5
            清水|0|0|0|0|
            热水|0|0|0|0|
            温水|0|0|0|0|
            冷水|0|0|0|0|
            小葱|27|1.6|0.3|4.9|5
            鸡蛋|143|12.6|9.5|1.1|50
            蒜|126|4.5|0.2|27.6|5
            淀粉|346|0.3|0.1|85|
            白砂糖|387|0|0|99.9|
            葱|30|1.7|0.3|6.5|10
            白胡椒粉|296|10.4|2.1|64.5|
            老抽|70|5.6|0.1|13|
            胡萝卜|39|1|0.2|8.8|100
            香油|898|0|99.7|0.2|
            青椒|22|1|0.2|5.4|80
            番茄|18|0.9|0.2|3.9|150
            五花肉|508|9|53|0|
            猪里脊肉|155|20.2|7.9|0.7|
            西兰花|36|4.1|0.6|4.3|300
            大蒜|126|4.5|0.2|27.6|5
            香菜|31|1.8|0.4|6.2|2
            洋葱|40|1.1|0.1|9.3|150
            白芝麻|559|19.1|46.1|24|
            嫩豆腐|57|5.7|3|3.9|
            郫县豆瓣酱|178|5.5|8|20|
            鸡胸肉|133|24.6|1.9|0.6|
            干辣椒|300|15|12|55|
            香醋|60|0.4|0.3|13|
            冰糖|397|0|0|99.3|
            八角|337|18|16|50|1
            土豆|77|2|0.2|17.2|150
            白醋|31|0.4|0.2|6.9|
            虾仁|93|18.6|0.8|2.8|
            面粉|364|10.3|1.1|76.3|
            白糖|387|0|0|99.9|
            番茄酱|101|1.2|0.3|23.4|
            蒸鱼豉油|55|5|0|8|
            黄瓜|15|0.8|0.2|2.9|150
            花椒|316|6.7|8.9|66.5|
            橄榄油|899|0|99.9|0|
            黑胡椒碎|251|10.4|3.3|64.5|
            蚝油|114|1.5|0.2|26|
            隔夜米饭|116|2.6|0.3|25.9|
            青豆|81|5.4|0.4|15|
            熟白芝麻|559|19.1|46.1|24|
            蜂蜜|321|0.4|1.9|75.6|
            小米辣|30|1.6|0.3|5.8|2
            大葱|30|1.7|0.3|6.5|60
            鸡蛋清|60|11.6|0.1|3.1|33
            牛腩|332|17|29|0|
            鸡翅中|194|17.4|11.8|4.6|35
            可乐|43|0|0|10.8|
            鲈鱼|105|18.6|3.4|0|400
            牛肉末|155|20|8|0|
            花椒粉|316|6.7|8.9|66.5|
            蒜苗|40|2.1|0.4|8|15
            熟花生米|567|25.8|49.2|16.1|
            干木耳|205|12.1|1.5|65.6|
            上海青|15|1.5|0.3|2.7|70
            鲜香菇|26|2.2|0.3|5.2|20
            水淀粉|346|0.3|0.1|85|
            紫菜|250|26.7|1.1|44.1|
            虾皮|153|30.7|2.2|2.5|
            基围虾|101|18.2|1.4|3.9|15
            龙口粉丝|338|0.8|0.2|83.4|50
            细面条|280|8.5|1.6|58|
            无糖酸奶|62|3.5|3.3|4.7|
            香蕉|93|1.4|0.2|22|120
            草莓|32|1|0.2|7.1|15
            即食燕麦片|377|15|6.7|61|40
            小米|361|9|3.1|75.1|
            南瓜|23|0.7|0.1|5.3|
            枸杞|258|13.9|1.5|64.1|
            全麦吐司|246|9|4|46|30
            生菜|15|1.3|0.3|2|10
            火腿片|220|16|16|2|15
            沙拉酱|724|1|79|3|
            豆豉|254|24.1|3.5|36.9|
            鱼头|97|17|3|0|500
            剁椒|45|1.5|0.5|8|
            北豆腐|98|12.2|4.8|2|
            火腿|330|16|27.4|4.9|
            玉米粒|106|4|1.2|22.8|
            猪绞肉|395|13.6|37|0|
            荸荠|61|1.2|0.2|14.2|15
            大白菜|17|1.5|0.1|3.2|
            牛里脊|107|22.2|0.9|0.5|
            香菇|26|2.2|0.3|5.2|20
            龙井茶|0|0|0|0|
            海蛎|73|5.3|2.1|8.2|15
            红薯淀粉|346|0.2|0.1|85|
            青蒜|40|2.1|0.4|8|15
            笋干|153|26|1.5|30|
            茄子|21|1.1|0.2|4.9|250
            土豆淀粉|346|0.1|0.1|85|
            三黄鸡|181|16.7|12.2|0.3|1200
            宽面条|280|8.5|1.6|58|
            米线|92|1.5|0.2|21|
            鹌鹑蛋|160|12.8|11.1|2.1|10
            豆皮|410|44.6|17.4|18.8|
            豆芽|18|2.1|0.1|2.9|
            韭菜|25|2.4|0.4|4.5|
            鸡汤|27|2.5|1.5|0.8|
            去骨鸡腿|181|19|11|0|150
            米饭|116|2.6|0.3|25.9|
            韩式泡菜|18|1.5|0.3|3.5|
            韩式辣酱|200|5|2|40|
            韩式大酱|190|12|6|25|
            大虾|93|18.6|0.8|2.8|25
            草菇|27|2.7|0.2|4.3|15
            香茅|99|1.8|0.5|25.6|15
            南姜|41|1.3|0.6|10.3|5
            柠檬叶|47|0.8|0.3|12|0.5
            鱼露|50|5|0|8|
            柠檬|37|1.1|0.3|6.2|100
            椰浆|230|2.3|23.8|5.5|
            冬阴功酱|150|3|7|20|
            """;

    private static final Map<String, Food> FOODS = new HashMap<>();
    private static final Map<String, String> ALIASES = Map.of(
            "西红柿", "番茄",
            "马铃薯", "土豆",
            "蒜头", "大蒜",
            "青葱", "小葱",
            "酱油", "生抽");


    /** 英文食材名 → 中文标准名（营养成分表查表用）。 */
    private static final Map<String, String> EN_ALIASES = Map.ofEntries(
            Map.entry("all-purpose flour", "面粉"),
            Map.entry("banana", "香蕉"),
            Map.entry("bean sprouts", "豆芽"),
            Map.entry("beef brisket", "牛腩"),
            Map.entry("beef tenderloin", "牛里脊"),
            Map.entry("bell pepper", "青椒"),
            Map.entry("bird's eye chili", "小米辣"),
            Map.entry("bird’s eye chili", "小米辣"),
            Map.entry("black pepper", "黑胡椒碎"),
            Map.entry("black vinegar", "香醋"),
            Map.entry("bok choi", "上海青"),
            Map.entry("bok choy", "上海青"),
            Map.entry("boneless chicken thigh", "去骨鸡腿"),
            Map.entry("broccoli", "西兰花"),
            Map.entry("carrot", "胡萝卜"),
            Map.entry("chicken breast", "鸡胸肉"),
            Map.entry("chicken stock", "鸡汤"),
            Map.entry("chicken thigh", "去骨鸡腿"),
            Map.entry("chicken wings", "鸡翅中"),
            Map.entry("chili bean paste", "郫县豆瓣酱"),
            Map.entry("chinese chives", "韭菜"),
            Map.entry("chives", "韭菜"),
            Map.entry("chopped chili", "剁椒"),
            Map.entry("cilantro", "香菜"),
            Map.entry("coconut milk", "椰浆"),
            Map.entry("cola", "可乐"),
            Map.entry("cold water", "冷水"),
            Map.entry("cooked rice", "米饭"),
            Map.entry("cooking oil", "食用油"),
            Map.entry("cooking wine", "料酒"),
            Map.entry("corn kernels", "玉米粒"),
            Map.entry("corn starch", "淀粉"),
            Map.entry("cornstarch", "淀粉"),
            Map.entry("cracked black pepper", "黑胡椒碎"),
            Map.entry("cucumber", "黄瓜"),
            Map.entry("dark soy sauce", "老抽"),
            Map.entry("day old rice", "隔夜米饭"),
            Map.entry("day-old rice", "隔夜米饭"),
            Map.entry("dried bamboo shoots", "笋干"),
            Map.entry("dried chili", "干辣椒"),
            Map.entry("dried shrimp", "虾皮"),
            Map.entry("dried wood ear", "干木耳"),
            Map.entry("egg", "鸡蛋"),
            Map.entry("egg white", "鸡蛋清"),
            Map.entry("egg whites", "鸡蛋清"),
            Map.entry("eggplant", "茄子"),
            Map.entry("eggs", "鸡蛋"),
            Map.entry("fermented black beans", "豆豉"),
            Map.entry("firm tofu", "北豆腐"),
            Map.entry("fish head", "鱼头"),
            Map.entry("fish sauce", "鱼露"),
            Map.entry("flour", "面粉"),
            Map.entry("free range chicken", "三黄鸡"),
            Map.entry("free-range chicken", "三黄鸡"),
            Map.entry("fresh shiitake", "鲜香菇"),
            Map.entry("galangal", "南姜"),
            Map.entry("garlic", "大蒜"),
            Map.entry("garlic sprouts", "蒜苗"),
            Map.entry("ginger", "姜"),
            Map.entry("gochujang", "韩式辣酱"),
            Map.entry("goji berries", "枸杞"),
            Map.entry("green garlic", "青蒜"),
            Map.entry("green onion", "小葱"),
            Map.entry("green peas", "青豆"),
            Map.entry("green pepper", "青椒"),
            Map.entry("ground sichuan pepper", "花椒粉"),
            Map.entry("ground white pepper", "白胡椒粉"),
            Map.entry("ham", "火腿"),
            Map.entry("ham slices", "火腿片"),
            Map.entry("honey", "蜂蜜"),
            Map.entry("hot water", "热水"),
            Map.entry("instant oats", "即食燕麦片"),
            Map.entry("kaffir lime leaves", "柠檬叶"),
            Map.entry("ketchup", "番茄酱"),
            Map.entry("kimchi", "韩式泡菜"),
            Map.entry("korean kimchi", "韩式泡菜"),
            Map.entry("korean soybean paste", "韩式大酱"),
            Map.entry("lemon", "柠檬"),
            Map.entry("lemongrass", "香茅"),
            Map.entry("lettuce", "生菜"),
            Map.entry("light soy sauce", "生抽"),
            Map.entry("longjing tea", "龙井茶"),
            Map.entry("millet", "小米"),
            Map.entry("minced beef", "牛肉末"),
            Map.entry("minced pork", "猪绞肉"),
            Map.entry("napa cabbage", "大白菜"),
            Map.entry("olive oil", "橄榄油"),
            Map.entry("onion", "洋葱"),
            Map.entry("oyster mushrooms", "草菇"),
            Map.entry("oyster sauce", "蚝油"),
            Map.entry("oysters", "海蛎"),
            Map.entry("peeled shrimp", "虾仁"),
            Map.entry("pixian chili bean paste", "郫县豆瓣酱"),
            Map.entry("plain flour", "面粉"),
            Map.entry("plain yogurt", "无糖酸奶"),
            Map.entry("pork belly", "五花肉"),
            Map.entry("pork tenderloin", "猪里脊肉"),
            Map.entry("potato", "土豆"),
            Map.entry("potato starch", "土豆淀粉"),
            Map.entry("potatoes", "土豆"),
            Map.entry("prawns", "大虾"),
            Map.entry("pumpkin", "南瓜"),
            Map.entry("quail egg", "鹌鹑蛋"),
            Map.entry("quail eggs", "鹌鹑蛋"),
            Map.entry("rice noodles", "米线"),
            Map.entry("rice vinegar", "白醋"),
            Map.entry("rice wine", "料酒"),
            Map.entry("roasted peanuts", "熟花生米"),
            Map.entry("rock sugar", "冰糖"),
            Map.entry("salad dressing", "沙拉酱"),
            Map.entry("salt", "盐"),
            Map.entry("scallion", "葱"),
            Map.entry("scallions", "葱"),
            Map.entry("sea bass", "鲈鱼"),
            Map.entry("seasoned soy sauce for seafood", "蒸鱼豉油"),
            Map.entry("seaweed", "紫菜"),
            Map.entry("sesame oil", "香油"),
            Map.entry("sesame seeds", "白芝麻"),
            Map.entry("shiitake", "香菇"),
            Map.entry("shiitake mushroom", "香菇"),
            Map.entry("shiitake mushrooms", "香菇"),
            Map.entry("shrimp", "虾仁"),
            Map.entry("sichuan pepper", "花椒"),
            Map.entry("sichuan peppercorn", "花椒"),
            Map.entry("silken tofu", "嫩豆腐"),
            Map.entry("soy sauce", "生抽"),
            Map.entry("spring onion", "小葱"),
            Map.entry("star anise", "八角"),
            Map.entry("starch", "淀粉"),
            Map.entry("starch slurry", "水淀粉"),
            Map.entry("steamed rice", "米饭"),
            Map.entry("straw mushrooms", "草菇"),
            Map.entry("strawberries", "草莓"),
            Map.entry("strawberry", "草莓"),
            Map.entry("sugar", "白砂糖"),
            Map.entry("sweet potato starch", "红薯淀粉"),
            Map.entry("thin noodles", "细面条"),
            Map.entry("toasted sesame", "熟白芝麻"),
            Map.entry("toasted sesame seeds", "熟白芝麻"),
            Map.entry("tofu skin", "豆皮"),
            Map.entry("tom yum paste", "冬阴功酱"),
            Map.entry("tomato", "番茄"),
            Map.entry("tomato paste", "番茄酱"),
            Map.entry("tomatoes", "番茄"),
            Map.entry("vegetable oil", "食用油"),
            Map.entry("vermicelli", "龙口粉丝"),
            Map.entry("warm water", "温水"),
            Map.entry("water", "清水"),
            Map.entry("water chestnut", "荸荠"),
            Map.entry("white pepper", "白胡椒粉"),
            Map.entry("white pepper powder", "白胡椒粉"),
            Map.entry("white sesame", "白芝麻"),
            Map.entry("white sugar", "白砂糖"),
            Map.entry("white vinegar", "白醋"),
            Map.entry("whole wheat toast", "全麦吐司"),
            Map.entry("whole-wheat toast", "全麦吐司"),
            Map.entry("wide noodles", "宽面条")
    );

    /** 个别食材的特殊单位重量：食材|单位 → 克。 */
    private static final Map<String, Double> UNIT_OVERRIDES = Map.ofEntries(
            Map.entry("姜|片", 5.0), Map.entry("姜|块", 15.0),
            Map.entry("蒜|瓣", 5.0), Map.entry("蒜|头", 40.0),
            Map.entry("大蒜|瓣", 5.0), Map.entry("大蒜|头", 40.0),
            Map.entry("南姜|片", 5.0), Map.entry("柠檬叶|片", 0.5));

    /** 通用计量单位重量（勺、碗、杯等），按常见家用规格估算。 */
    private static final Map<String, Double> UTENSIL_GRAMS = Map.of(
            "勺", 15.0, "汤匙", 15.0, "大勺", 15.0, "茶匙", 5.0, "小勺", 5.0,
            "碗", 250.0, "杯", 240.0);

    private static final Set<String> COUNT_UNITS = Set.of(
            "个", "只", "颗", "枚", "根", "条", "朵", "片", "块", "段", "把", "瓣", "头", "支");

    static {
        for (String line : DATA.strip().split("\\R")) {
            if (line.isBlank()) {
                continue;
            }
            String[] parts = line.split("\\|", -1);
            if (parts.length < 6) {
                continue;
            }
            Double piece = parts[5].isBlank() ? null : Double.parseDouble(parts[5]);
            FOODS.put(parts[0], new Food(parts[0],
                    Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                    Double.parseDouble(parts[3]), Double.parseDouble(parts[4]), piece));
        }
    }

    private IngredientNutritionTable() {
    }

    public static Food find(String rawName) {
        if (rawName == null) {
            return null;
        }
        String englishKey = rawName.trim().toLowerCase(Locale.ROOT)
                .replaceAll("\\([^)]*\\)", " ").replaceAll("\\s+", " ").trim();
        if (!englishKey.isEmpty()) {
            String mapped = EN_ALIASES.get(englishKey);
            if (mapped != null && FOODS.containsKey(mapped)) {
                return FOODS.get(mapped);
            }
            if (englishKey.endsWith("s")) {
                mapped = EN_ALIASES.get(englishKey.substring(0, englishKey.length() - 1));
                if (mapped != null && FOODS.containsKey(mapped)) {
                    return FOODS.get(mapped);
                }
            }
        }
        String name = IngredientCategory.cleanName(rawName);
        if (name.isEmpty()) {
            return null;
        }
        Food food = FOODS.get(name);
        if (food != null) {
            return food;
        }
        String alias = ALIASES.get(name);
        if (alias != null) {
            return FOODS.get(alias);
        }
        // 简单归一：去掉“新鲜/去皮/切块”等修饰后仍找不到就放弃
        for (String key : FOODS.keySet()) {
            if (key.length() >= 2 && name.contains(key)) {
                return FOODS.get(key);
            }
        }
        return null;
    }

    /**
     * 把“数量 + 单位”换算成克。无法可靠换算（例如“适量”、未知单位、缺少数值）时返回 null。
     */
    public static Double gramsOf(Food food, BigDecimal amount, String unit) {
        if (food == null || amount == null || amount.signum() <= 0) {
            return null;
        }
        double quantity = amount.doubleValue();
        String normalized = IngredientCategory.normalizeUnit(unit);
        if (normalized.isEmpty()) {
            return null;
        }
        Double direct = switch (normalized) {
            case "g" -> quantity;
            case "kg", "千克", "公斤" -> quantity * 1000;
            case "斤" -> quantity * 500;
            case "两" -> quantity * 50;
            case "ml", "毫升" -> quantity;
            case "L", "升" -> quantity * 1000;
            default -> null;
        };
        if (direct != null) {
            return direct;
        }
        Double override = UNIT_OVERRIDES.get(food.name() + "|" + normalized);
        if (override != null) {
            return quantity * override;
        }
        Double utensil = UTENSIL_GRAMS.get(normalized);
        if (utensil != null) {
            return quantity * utensil;
        }
        if (COUNT_UNITS.contains(normalized) && food.pieceGrams() != null) {
            return quantity * food.pieceGrams();
        }
        return null;
    }
}
