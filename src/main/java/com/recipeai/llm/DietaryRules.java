package com.recipeai.llm;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 基于词表的确定性饮食约束检查。
 *
 * <p>大模型有时会在生成的菜谱里忽略“忌口”“素食”等要求，仅仅依赖提示词并不可靠。
 * 这里把常见约束转成可检查的禁忌词表，同时用于生成后的校验和离线模拟器的候选筛选。</p>
 */
public final class DietaryRules {

    private static final List<String> MEAT = List.of(
            "猪肉", "猪蹄", "猪排", "猪油", "猪骨", "猪肝", "猪肚", "猪血", "猪里脊", "排骨",
            "五花肉", "培根", "火腿", "香肠", "腊肉", "腊肠", "午餐肉", "叉烧", "肉夹馍", "回锅肉",
            "红烧肉", "锅包肉", "烤肉", "肉末", "肉馅", "肉丝", "肉片", "肉丸", "肉松", "肉排", "肉块",
            "肉丁", "肉酱", "肉脯", "牛肉", "牛腩", "牛排", "肥牛", "牛丸", "牛骨", "牛腱", "牛肚",
            "牛筋", "牛尾", "羊肉", "羊排", "羊腿", "羊蝎子", "鸡肉", "鸡胸", "鸡腿", "鸡翅", "鸡丁",
            "鸡丝", "鸡排", "鸡块", "鸡汤", "鸡爪", "鸡胗", "鸡肝", "火鸡", "鸭肉", "鸭腿", "鸭翅",
            "鸭血", "鸭脖", "鹅肉", "兔肉", "驴肉", "鱼肉", "鱼片", "鱼块", "鱼头", "鱼尾", "鱼丸",
            "鱼排", "鱼汤", "鱼露", "鱼干", "鱼皮", "鱼子", "鲈鱼", "鲫鱼", "草鱼", "带鱼", "三文鱼",
            "鳕鱼", "黄鱼", "金枪鱼", "沙丁鱼", "鲍鱼", "鱿鱼", "章鱼", "墨鱼", "虾", "蟹", "扇贝",
            "蛤蜊", "牡蛎", "生蚝", "蚝油", "虾皮", "海参", "青口", "螺肉", "贝肉", "高汤", "骨汤"
    );
    private static final List<String> PORK = List.of(
            "猪", "五花肉", "培根", "火腿", "香肠", "腊肉", "腊肠", "午餐肉", "叉烧", "肉夹馍",
            "回锅肉", "红烧肉", "锅包肉", "排骨", "肉末", "肉馅", "肉丸", "肉松"
    );
    private static final List<String> DAIRY = List.of(
            "牛奶", "奶酪", "芝士", "黄油", "奶油", "酸奶", "炼乳", "乳酪", "奶粉", "淡奶油",
            "马苏里拉", "乳清", "乳脂", "全脂奶", "脱脂奶", "奶昔"
    );
    private static final List<String> EGG = List.of(
            "鸡蛋", "鸭蛋", "鹅蛋", "鹌鹑蛋", "咸蛋", "皮蛋", "松花蛋", "蛋清", "蛋黄", "蛋液",
            "蛋皮", "蛋花", "蛋饼", "蛋挞", "蛋炒饭", "蛋白霜", "蛋丝", "蛋饺"
    );
    private static final List<String> GLUTEN = List.of(
            "面粉", "面条", "面包", "吐司", "馒头", "花卷", "饺子皮", "馄饨皮", "包子", "烧饼",
            "饼干", "蛋糕", "酱油", "生抽", "老抽", "豉油", "蚝油", "大麦", "小麦", "燕麦", "黑麦",
            "全麦", "面筋", "意面", "乌冬", "泡面", "方便面", "啤酒", "挂面", "拉面", "刀削面",
            "拌面", "热干面", "荞麦面", "油条", "葱油饼", "千层饼"
    );
    private static final List<String> NUTS = List.of(
            "花生", "坚果", "核桃", "腰果", "杏仁", "松子", "榛子", "开心果", "夏威夷果", "碧根果",
            "花生酱", "芝麻酱", "芝麻", "松仁"
    );
    private static final List<String> SEAFOOD = List.of(
            "鱼肉", "鱼片", "鱼块", "鱼头", "鱼尾", "鱼丸", "鱼排", "鱼汤", "鱼露", "鱼干", "鱼皮",
            "鱼子", "鲈鱼", "鲫鱼", "草鱼", "带鱼", "三文鱼", "鳕鱼", "黄鱼", "金枪鱼", "沙丁鱼",
            "鲍鱼", "鱿鱼", "章鱼", "墨鱼", "虾", "蟹", "扇贝", "蛤蜊", "牡蛎", "生蚝", "蚝油", "海参",
            "青口", "螺", "虾皮", "虾米", "干贝", "瑶柱"
    );
    private static final List<String> SPICY = List.of(
            "辣椒", "小米辣", "朝天椒", "泡椒", "剁椒", "豆瓣酱", "郫县豆瓣", "花椒", "藤椒", "红油",
            "辣椒油", "辣椒粉", "辣椒面", "麻辣", "香辣", "酸辣", "老干妈", "油泼辣子"
    );
    private static final List<String> HONEY = List.of("蜂蜜", "蜂王浆");

    /* 英文词表：英文模式下模型输出的文字为英文，规则校验要能同样识别。 */
    private static final List<String> MEAT_EN = List.of(
            "pork", "beef", "chicken", "lamb", "mutton", "duck", "goose", "turkey", "bacon", "ham",
            "sausage", "steak", "meat", "poultry", "pork belly", "chicken breast", "chicken thigh",
            "chicken wing", "chicken stock", "beef broth", "lard", "gelatin", "fish", "shrimp",
            "prawn", "crab", "lobster", "oyster", "clam", "mussel", "anchovy", "tuna", "salmon",
            "cod", "bass", "sardine", "mackerel", "trout", "fish sauce");
    private static final List<String> PORK_EN = List.of(
            "pork", "bacon", "ham", "sausage", "lard", "pork belly");
    private static final List<String> DAIRY_EN = List.of(
            "milk", "cheese", "butter", "buttermilk", "cream", "yogurt", "yoghurt", "dairy",
            "mascarpone", "mozzarella", "parmesan", "ricotta", "custard");
    private static final List<String> EGG_EN = List.of(
            "egg", "eggs", "mayonnaise", "mayo", "meringue", "omelette", "omelet");
    private static final List<String> GLUTEN_EN = List.of(
            "flour", "noodle", "noodles", "bread", "toast", "pasta", "spaghetti", "wheat", "barley",
            "rye", "gluten", "couscous", "dumpling", "dumplings", "wrapper", "pita", "tortilla",
            "cracker", "crackers", "cake", "cakes", "beer", "soy sauce", "oyster sauce", "oats",
            "oatmeal", "seitan");
    private static final List<String> NUTS_EN = List.of(
            "peanut", "peanuts", "groundnut", "walnut", "walnuts", "cashew", "cashews", "almond",
            "almonds", "pistachio", "pistachios", "hazelnut", "hazelnuts", "pecan", "pecans",
            "macadamia", "brazil nut", "pine nut", "tree nut", "tree nuts", "praline", "sesame");
    private static final List<String> SEAFOOD_EN = List.of(
            "fish", "fishes", "shrimp", "shrimps", "prawn", "prawns", "crab", "crabs", "lobster",
            "lobsters", "crayfish", "crawfish", "oyster", "oysters", "clam", "clams", "mussel",
            "mussels", "scallop", "scallops", "squid", "octopus", "anchovy", "anchovies", "tuna",
            "salmon", "cod", "sardine", "sardines", "mackerel", "trout", "fish sauce", "bonito",
            "dried shrimp");
    private static final List<String> SPICY_EN = List.of(
            "chili", "chilies", "chilies", "chilli", "chillies", "chili oil", "chili sauce", "sriracha",
            "gochujang", "tabasco", "cayenne", "jalapeno", "jalapeño", "chipotle", "sichuan pepper",
            "chili flakes", "chili powder", "hot sauce", "spicy bean paste", "doubanjiang");
    private static final List<String> HONEY_EN = List.of("honey");

    private DietaryRules() {
    }

    /** 返回所有被违反的饮食限制描述；空列表表示通过。 */
    public static List<String> violations(String text, List<String> dietary, List<String> avoid) {
        String content = text == null ? "" : text;
        String lower = content.toLowerCase(Locale.ROOT);
        String dairySafe = lower.replaceAll("(coconut|almond|soy|soya|oat|rice|cashew|hemp)\\s+(milk|cream)", " ");
        Set<String> result = new LinkedHashSet<>();
        if (dietary != null) {
            boolean vegan = containsAny(dietary, "纯素", "全素", "vegan");
            boolean vegetarian = containsAny(dietary, "素食", "蛋奶素", "vegetarian", "vegetarian-friendly");
            if (vegan) {
                hits(result, "纯素", content, lower, dairySafe, MEAT, MEAT_EN);
                hits(result, "纯素", content, lower, dairySafe, EGG, EGG_EN);
                hits(result, "纯素", content, lower, dairySafe, DAIRY, DAIRY_EN);
                hits(result, "纯素", content, lower, dairySafe, HONEY, HONEY_EN);
            } else if (vegetarian) {
                hits(result, "素食", content, lower, dairySafe, MEAT, MEAT_EN);
            }
            if (containsAny(dietary, "无乳", "乳糖不耐", "不吃乳", "dairy-free", "dairy free", "lactose")) {
                hits(result, "无乳制品", content, lower, dairySafe, DAIRY, DAIRY_EN);
            }
            if (containsAny(dietary, "无蛋", "不吃蛋", "蛋过敏", "egg-free", "egg free")) {
                hits(result, "无蛋", content, lower, dairySafe, EGG, EGG_EN);
            }
            if (containsAny(dietary, "无麸质", "麸质不耐", "不含麸质", "gluten-free", "gluten free")) {
                hits(result, "无麸质", content, lower, dairySafe, GLUTEN, GLUTEN_EN);
            }
            if (containsAny(dietary, "清真", "halal")) {
                hits(result, "清真", content, lower, dairySafe, PORK, PORK_EN);
            }
            if (containsAny(dietary, "不吃辣", "无辣", "免辣", "不辣", "no spicy", "not spicy", "no-spicy", "mild")) {
                hits(result, "不吃辣", content, lower, dairySafe, SPICY, SPICY_EN);
            }
            if (containsAny(dietary, "无坚果", "坚果过敏", "不吃坚果", "nut-free", "nut free")) {
                hits(result, "无坚果", content, lower, dairySafe, NUTS, NUTS_EN);
            }
            if (containsAny(dietary, "无海鲜", "海鲜过敏", "不吃海鲜", "无水产", "seafood-free", "shellfish-free")) {
                hits(result, "无海鲜", content, lower, dairySafe, SEAFOOD, SEAFOOD_EN);
            }
        }
        if (avoid != null) {
            for (String raw : avoid) {
                if (raw == null) {
                    continue;
                }
                String term = raw.trim();
                if (!term.isEmpty() && containsTerm(content, lower, term)) {
                    result.add("忌口食材「" + term + "」出现在菜谱中，必须完全移除或替换");
                }
            }
        }
        return new ArrayList<>(result);
    }

    public static boolean isCompatible(String text, List<String> dietary, List<String> avoid) {
        return violations(text, dietary, avoid).isEmpty();
    }

    private static void hits(Set<String> result, String label, String content, String lower, String dairySafe,
                             List<String> zhTokens, List<String> enTokens) {
        List<String> matched = new ArrayList<>();
        for (String token : zhTokens) {
            if (content.contains(token) && !matched.contains(token)) {
                matched.add(token);
            }
        }
        String enSource = enTokens == DAIRY_EN ? dairySafe : lower;
        for (String token : enTokens) {
            if (containsWord(enSource, token) && !matched.contains(token)) {
                matched.add(token);
            }
        }
        if (!matched.isEmpty()) {
            List<String> shown = matched.subList(0, Math.min(4, matched.size()));
            result.add("饮食限制「" + label + "」未满足：菜谱中出现「" + String.join("、", shown) + "」");
        }
    }

    private static boolean containsWord(String lower, String phrase) {
        String p = phrase.toLowerCase(Locale.ROOT);
        return java.util.regex.Pattern.compile("(?<![a-z])" + java.util.regex.Pattern.quote(p) + "(?![a-z])")
                .matcher(lower).find();
    }

    private static boolean containsTerm(String content, String lower, String term) {
        boolean ascii = term.chars().allMatch(c -> c < 128);
        if (!ascii) {
            return content.contains(term);
        }
        String p = term.toLowerCase(Locale.ROOT);
        if (containsWord(lower, p)) {
            return true;
        }
        return !p.endsWith("s") && containsWord(lower, p + "s");
    }

    private static boolean containsAny(List<String> values, String... keywords) {
        for (String value : values) {
            if (value == null) {
                continue;
            }
            for (String keyword : keywords) {
                if (value.contains(keyword)) {
                    return true;
                }
            }
        }
        return false;
    }
}
