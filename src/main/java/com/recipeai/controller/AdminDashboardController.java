package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.service.CacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 系统仪表盘：缓存命中率、模型调用质量与各表数据规模的可视化数据。 */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final JdbcTemplate jdbcTemplate;
    private final CacheService cacheService;

    @GetMapping
    public ApiResponse<Map<String, Object>> dashboard() {
        Map<String, Object> out = new LinkedHashMap<>();

        long hits = cacheService.hits();
        long misses = cacheService.misses();
        long total = hits + misses;
        Map<String, Object> cache = new LinkedHashMap<>();
        cache.put("hits", hits);
        cache.put("misses", misses);
        cache.put("hitRate", total == 0 ? null : Math.round(hits * 1000.0 / total) / 10.0);
        cache.put("available", cacheService.isEnabled());
        cache.put("degraded", cacheService.isDegraded());
        out.put("cache", cache);

        Map<String, Object> gen = new LinkedHashMap<>();
        gen.put("total", count("generation_record"));
        gen.put("success", count("generation_record", "WHERE status = 'SUCCESS'"));
        gen.put("failed", count("generation_record", "WHERE status = 'FAILED'"));
        gen.put("avgLatencyMs", jdbcTemplate.queryForObject(
                "SELECT COALESCE(AVG(latency_ms), 0) FROM generation_record", Double.class));
        gen.put("avgAttempts", jdbcTemplate.queryForObject(
                "SELECT COALESCE(AVG(attempts), 0) FROM generation_record", Double.class));
        gen.put("tokens", jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(COALESCE(prompt_tokens, 0) + COALESCE(completion_tokens, 0)), 0) "
                        + "FROM generation_record", Long.class));
        out.put("generation", gen);

        LocalDate weekStart = LocalDate.now().with(java.time.DayOfWeek.MONDAY);
        Map<String, Object> week = new LinkedHashMap<>();
        week.put("generations", count("generation_record", "WHERE created_at >= '" + weekStart + "'"));
        week.put("newRecipes", count("recipe", "WHERE created_at >= '" + weekStart + "'"));
        out.put("week", week);

        List<Map<String, Object>> tables = new ArrayList<>();
        for (String name : TABLES) {
            tables.add(Map.of("name", name, "rows", count(name)));
        }
        out.put("tables", tables);

        out.put("social", Map.of(
                "likes", count("recipe_like"),
                "comments", count("recipe_comment"),
                "follows", count("user_follow")));
        out.put("generatedAt", LocalDateTime.now().toString());
        return ApiResponse.ok(out);
    }

    private long count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }

    private long count(String table, String where) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " " + where, Long.class);
    }

    private static final String[] TABLES = {
            "recipe", "recipe_ingredient", "recipe_step", "recipe_revision", "recipe_like",
            "recipe_comment", "user_follow", "favorite", "generation_record", "meal_plan",
            "meal_plan_item", "shopping_check", "prompt_template", "seed_recipe", "eval_run",
            "sys_user", "user_token", "user_preference"
    };
}
