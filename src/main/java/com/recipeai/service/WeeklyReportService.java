package com.recipeai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.config.LlmProperties;
import com.recipeai.domain.GenerationRecord;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.llm.LlmMessage;
import com.recipeai.llm.LlmRequest;
import com.recipeai.llm.LlmResponse;
import com.recipeai.llm.OpenAiCompatibleClient;
import com.recipeai.mapper.GenerationRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 一周饮食周报：汇总本周成功生成的菜谱营养，可选调用大模型生成一段均衡度报告。
 * mock 模式下使用本地模板文本，不调用大模型。
 */
@Service
@RequiredArgsConstructor
public class WeeklyReportService {

    private final GenerationRecordMapper generationRecordMapper;
    private final RecipeService recipeService;
    private final LlmProperties llmProperties;
    private final ObjectMapper objectMapper;
    private final CacheService cacheService;

    /** 本周（自周一起）的数据汇总。 */
    public Map<String, Object> overview(Long userId) {
        WeeklyData data = weeklyData(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("weekStart", data.weekStart().toString());
        out.put("dishCount", data.dishCount());
        out.put("generationCount", data.generationCount());
        out.put("totalKcal", data.totalKcal());
        out.put("protein", round(data.protein()));
        out.put("fat", round(data.fat()));
        out.put("carbs", round(data.carbs()));
        out.put("cuisines", data.cuisines());
        out.put("titles", data.titles());
        out.put("days", data.days());
        out.put("report", cacheService.get(cacheKey(userId)));
        out.put("provider", llmProperties.isMock() ? "mock" : llmProperties.getModel());
        return out;
    }

    /** 按钮触发生成报告：真实模型调用 LLM，mock 模式用本地模板；结果缓存 1 小时。 */
    public String generate(Long userId) {
        WeeklyData data = weeklyData(userId);
        if (data.dishCount() == 0) {
            throw new com.recipeai.common.BusinessException("本周还没有成功生成的菜谱，先去写一道菜吧。");
        }
        String cached = cacheService.get(cacheKey(userId));
        if (cached != null && !cached.isBlank()) {
            return cached;
        }
        String text;
        if (llmProperties.isMock()) {
            text = mockReport(data);
        } else {
            OpenAiCompatibleClient client = new OpenAiCompatibleClient(llmProperties, objectMapper);
            LlmResponse resp = client.chat(new LlmRequest(
                    List.of(new LlmMessage("user", buildPrompt(data))), 0.6, 700, false, null));
            text = resp.content() == null ? "" : resp.content().trim();
        }
        if (text.isBlank()) {
            text = mockReport(data);
        }
        cacheService.put(cacheKey(userId), text, java.time.Duration.ofHours(1));
        return text;
    }

    private String cacheKey(Long userId) {
        return "shiwu:weekly-report:" + userId + ":" + LocalDate.now().with(DayOfWeek.MONDAY);
    }

    private WeeklyData weeklyData(Long userId) {
        LocalDate weekStart = LocalDate.now().with(DayOfWeek.MONDAY);
        LocalDateTime start = weekStart.atStartOfDay();
        List<Long> ids = generationRecordMapper.selectWeeklyRecipeIds(userId, start);
        Set<Long> unique = new LinkedHashSet<>(ids);
        WeeklyData data = new WeeklyData(weekStart);
        data.generationCount = ids.size();
        for (Long id : unique) {
            try {
                RecipeDetail d = recipeService.detail(id, userId);
                data.dishCount += 1;
                data.titles.add(d.title());
                if (d.cuisine() != null && !data.cuisines().contains(d.cuisine())) {
                    data.cuisines.add(d.cuisine());
                }
                int kcal = d.caloriesPerServing() == null ? 0 : d.caloriesPerServing().intValue();
                data.totalKcal += kcal;
                data.protein += d.proteinPerServing() == null ? 0 : d.proteinPerServing().doubleValue();
                data.fat += d.fatPerServing() == null ? 0 : d.fatPerServing().doubleValue();
                data.carbs += d.carbsPerServing() == null ? 0 : d.carbsPerServing().doubleValue();
                data.days.add(new DayPoint(LocalDate.now().toString(), 1, kcal));
            } catch (Exception e) {
                // 菜谱被删除或无权限时跳过，不影响整体周报
            }
        }
        return data;
    }

    private String buildPrompt(WeeklyData data) {
        return "你是一位营养顾问。根据用户本周通过 AI 菜谱系统生成的家常菜数据，写一段 150 字左右的中文饮食均衡度报告，"
                + "并给出 3 条具体的下周饮食建议。要求语气亲切、面向家庭厨房用户，用「」标注重点词。\n"
                + "数据：共生成 " + data.dishCount() + " 道菜（覆盖菜系：" + String.join("、", data.cuisines()) + "），"
                + "累计热量约 " + Math.round(data.totalKcal()) + " kcal，蛋白质 " + Math.round(data.protein())
                + " g，脂肪 " + Math.round(data.fat()) + " g，碳水 " + Math.round(data.carbs()) + " g。"
                + "涉及的菜：" + String.join("、", data.titles()) + "。";
    }

    private String mockReport(WeeklyData data) {
        int dailyAvg = data.dishCount() == 0 ? 0 : (int) (data.totalKcal() / data.dishCount());
        return "本周你共生成 " + data.dishCount() + " 道家常菜，覆盖「" + String.join("」「", data.cuisines())
                + "」等 " + data.cuisines().size() + " 个菜系，累计热量约 " + Math.round(data.totalKcal())
                + " kcal，平均每道 " + dailyAvg + " kcal。"
                + "整体搭配以家常口味为主，蛋白质与碳水的比例较为均衡。"
                + "下周建议：1. 交替使用红肉与鱼虾，控制单菜热量；2. 每天安排一道绿叶蔬菜；3. 主食尝试杂粮替换，丰富膳食纤维。";
    }

    private double round(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private record DayPoint(String date, int dishes, int kcal) {}

    private static final class WeeklyData {
        final LocalDate weekStart;
        int generationCount;
        int dishCount;
        int totalKcal;
        double protein;
        double fat;
        double carbs;
        final List<String> titles = new ArrayList<>();
        final List<String> cuisines = new ArrayList<>();
        final List<DayPoint> days = new ArrayList<>();

        WeeklyData(LocalDate weekStart) { this.weekStart = weekStart; }

        LocalDate weekStart() { return weekStart; }
        int dishCount() { return dishCount; }
        int generationCount() { return generationCount; }
        int totalKcal() { return totalKcal; }
        double protein() { return protein; }
        double fat() { return fat; }
        double carbs() { return carbs; }
        List<String> cuisines() { return cuisines; }
        List<String> titles() { return titles; }
        List<DayPoint> days() { return days; }
    }
}
