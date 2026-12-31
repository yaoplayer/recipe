package com.recipeai.common;

import com.recipeai.dto.recipe.AllergenView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 过敏原自动识别：从菜名、简介、食材名与备注、步骤、小贴士中扫描 8 类常见过敏原。
 * 纯本地词表规则、不调用大模型；中英文关键词都支持，用于给菜谱打“含：蛋、大豆”之类的提示标签。
 */
public final class AllergenScanner {

    private record Rule(String code, String name, String nameEn, List<String> zhKeywords, Pattern enPattern) {
    }

    private static final List<String> PLANT_MILK_EXCLUSIONS = List.of(
            "coconut milk", "coconut cream", "almond milk", "soy milk", "soya milk", "oat milk",
            "rice milk", "cashew milk", "hemp milk", "peanut butter");

    private static final List<String> NO_FISH_WORDS = List.of("鱿鱼", "章鱼", "墨鱼", "鲍鱼", "鱼香");

    private static final List<Rule> RULES = List.of(
            rule("gluten", "麸质", "Gluten",
                    List.of("面粉", "面条", "挂面", "拉面", "面包", "吐司", "馒头", "花卷", "包子", "烧饼",
                            "饺子皮", "馄饨皮", "饺子", "馄饨", "饼干", "蛋糕", "酱油", "生抽", "老抽", "豉油",
                            "蚝油", "大麦", "小麦", "燕麦", "黑麦", "全麦", "面筋", "意面", "乌冬", "泡面",
                            "方便面", "啤酒", "油条", "葱油饼", "千层饼", "荞麦面", "面疙瘩", "面粉"),
                    "flour|bread|breads|noodle|noodles|pasta|spaghetti|wheat|barley|rye|gluten|toast|baguette|couscous|dumpling|dumplings|wrapper|wrappers|pita|tortilla|cracker|crackers|cake|cakes|beer|soy sauce|oyster sauce|oats|oatmeal|seitan"),
            rule("egg", "蛋", "Egg",
                    List.of("鸡蛋", "鸭蛋", "鹅蛋", "鹌鹑蛋", "咸蛋", "皮蛋", "松花蛋", "蛋清", "蛋黄",
                            "蛋液", "蛋皮", "蛋花", "蛋饼", "蛋挞", "蛋炒饭", "蛋白霜", "蛋丝", "蛋饺", "蛋"),
                    "egg|eggs|mayonnaise|mayo|meringue|custard|omelette|omelet"),
            rule("dairy", "乳制品", "Dairy",
                    List.of("牛奶", "奶酪", "芝士", "黄油", "奶油", "酸奶", "炼乳", "乳酪", "奶粉", "淡奶油",
                            "马苏里拉", "乳清", "乳脂", "全脂奶", "脱脂奶", "奶昔", "芝士片"),
                    "milk|cheese|butter|buttermilk|cream|yogurt|yoghurt|dairy|mascarpone|mozzarella|parmesan|ricotta|ghee"),
            rule("crustacean", "甲壳类", "Crustaceans",
                    List.of("虾", "虾仁", "虾皮", "虾米", "基围虾", "对虾", "明虾", "龙虾", "小龙虾", "皮皮虾",
                            "蟹", "螃蟹", "蟹肉", "蟹柳"),
                    "shrimp|shrimps|prawn|prawns|crab|crabs|lobster|lobsters|crayfish|crawfish"),
            rule("fish", "鱼类", "Fish",
                    List.of("鱼露", "鱼头", "鱼丸", "鱼片", "鱼干", "鱼皮", "鱼排", "三文鱼", "鳕鱼", "鲈鱼",
                            "鲤鱼", "草鱼", "鲫鱼", "带鱼", "黄鱼", "金枪鱼", "沙丁鱼", "鲳鱼", "鳗鱼", "鱼"),
                    "fish|fishes|anchovy|anchovies|salmon|tuna|cod|bass|sardine|sardines|mackerel|trout|fish sauce|bonito|haddock|halibut|snapper|eel"),
            rule("peanut", "花生", "Peanut",
                    List.of("花生", "花生酱", "花生米", "花生碎", "花生油"),
                    "peanut|peanuts|groundnut|groundnuts"),
            rule("soy", "大豆", "Soy",
                    List.of("大豆", "黄豆", "豆腐", "豆皮", "豆干", "豆浆", "豆豉", "腐竹", "毛豆", "味噌",
                            "酱油", "生抽", "老抽", "豆瓣酱", "郫县豆瓣", "豆奶", "纳豆", "腐乳", "豆腐乳", "豆花"),
                    "soy|soya|soybean|soybeans|tofu|miso|tempeh|edamame|soy sauce|bean paste|tamari|bean curd"),
            rule("tree_nut", "坚果", "Tree nuts",
                    List.of("核桃", "腰果", "杏仁", "松子", "榛子", "开心果", "夏威夷果", "碧根果", "坚果",
                            "巴旦木", "坚果碎", "杏仁片"),
                    "walnut|walnuts|cashew|cashews|almond|almonds|pistachio|pistachios|hazelnut|hazelnuts|pecan|pecans|macadamia|brazil nut|pine nut|tree nut|tree nuts|praline")
    );

    private AllergenScanner() {
    }

    /** 扫描任意若干段文本，返回命中的过敏原（按固定顺序，去重）。 */
    public static List<AllergenView> scan(String... texts) {
        StringBuilder sb = new StringBuilder();
        if (texts != null) {
            for (String text : texts) {
                if (text != null && !text.isBlank()) {
                    sb.append(text).append('\n');
                }
            }
        }
        return scanText(sb.toString());
    }

    /** 扫描 list 中的所有文本片段。 */
    public static List<AllergenView> scan(List<String> texts) {
        StringBuilder sb = new StringBuilder();
        if (texts != null) {
            for (String text : texts) {
                if (text != null && !text.isBlank()) {
                    sb.append(text).append('\n');
                }
            }
        }
        return scanText(sb.toString());
    }

    private static List<AllergenView> scanText(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String zh = raw;
        String en = raw.toLowerCase(Locale.ROOT);
        String dairySafe = en;
        for (String exclusion : PLANT_MILK_EXCLUSIONS) {
            dairySafe = dairySafe.replace(exclusion, " ");
        }
        String fishText = zh;
        for (String word : NO_FISH_WORDS) {
            fishText = fishText.replace(word, "");
        }
        List<AllergenView> hits = new ArrayList<>();
        for (Rule rule : RULES) {
            boolean hit = false;
            String zhSource = "fish".equals(rule.code()) ? fishText : zh;
            for (String keyword : rule.zhKeywords()) {
                if (zhSource.contains(keyword)) {
                    hit = true;
                    break;
                }
            }
            String enSource = "dairy".equals(rule.code()) ? dairySafe : en;
            if (!hit && rule.enPattern().matcher(enSource).find()) {
                hit = true;
            }
            if (hit) {
                hits.add(new AllergenView(rule.code(), rule.name(), rule.nameEn()));
            }
        }
        return hits;
    }

    private static Rule rule(String code, String name, String nameEn, List<String> zhKeywords, String enAlternatives) {
        return new Rule(code, name, nameEn, zhKeywords,
                Pattern.compile("(?<![a-z])(" + enAlternatives + ")(?![a-z])"));
    }
}
