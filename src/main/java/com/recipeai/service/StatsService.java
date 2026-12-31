package com.recipeai.service;

import com.recipeai.common.PageResult;
import com.recipeai.config.CacheProperties;
import com.recipeai.domain.GenerationRecord;
import com.recipeai.dto.generation.GenerationRequest;
import com.recipeai.dto.recipe.RecipeCard;
import com.recipeai.dto.stats.DailyCount;
import com.recipeai.dto.stats.NameCount;
import com.recipeai.dto.stats.StatsOverview;
import com.recipeai.mapper.FavoriteMapper;
import com.recipeai.mapper.GenerationRecordMapper;
import com.recipeai.mapper.RecipeMapper;
import com.recipeai.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final RecipeMapper recipeMapper;
    private final FavoriteMapper favoriteMapper;
    private final GenerationRecordMapper generationRecordMapper;
    private final UserMapper userMapper;
    private final RecipeService recipeService;
    private final CacheService cacheService;
    private final CacheProperties cacheProperties;

    public StatsOverview overview(Long userId, boolean admin) {
        // 工作台聚合查询较多，缓存 60 秒；菜谱/收藏/生成/注册等写操作会递增 stats:ver 让缓存立即失效。
        String cacheKey = "stats:overview:v" + cacheService.version("stats:ver")
                + ":" + userId + ":" + (admin ? 1 : 0);
        StatsOverview cached = cacheService.getJson(cacheKey, StatsOverview.class);
        if (cached != null) {
            return cached;
        }
        long recipeTotal = recipeMapper.countPublished();
        long myRecipeTotal = recipeMapper.countPublishedByOwner(userId);
        long favoriteTotal = favoriteMapper.countByUser(userId);
        long generationTotal = generationRecordMapper.countByUser(userId);
        long success = generationRecordMapper.countByUserAndStatus(userId, "SUCCESS");
        long failed = generationRecordMapper.countByUserAndStatus(userId, "FAILED");
        double successRate = generationTotal == 0 ? 0 : Math.round(success * 1000.0 / generationTotal) / 10.0;
        long avgLatencyMs = Math.round(generationRecordMapper.avgLatencyByUser(userId));

        PageResult<RecipeCard> recent = recipeService.list(userId, 1, 6, null, null, null, null,
                false, false, "latest");
        List<NameCount> cuisines = recipeMapper.countByCuisine(6);

        LocalDate today = LocalDate.now();
        LocalDateTime since = today.minusDays(6).atStartOfDay();
        Map<LocalDate, long[]> counts = new HashMap<>();
        for (GenerationRecord record : generationRecordMapper.findByUserSince(userId, since)) {
            if (record.getCreatedAt() == null) {
                continue;
            }
            long[] pair = counts.computeIfAbsent(record.getCreatedAt().toLocalDate(), key -> new long[2]);
            pair[0]++;
            if ("SUCCESS".equals(record.getStatus())) {
                pair[1]++;
            }
        }
        List<DailyCount> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            long[] pair = counts.getOrDefault(date, new long[2]);
            trend.add(new DailyCount(date.toString(), pair[0], pair[1]));
        }
        Long userTotal = admin ? userMapper.countAll() : null;
        StatsOverview overview = new StatsOverview(recipeTotal, myRecipeTotal, favoriteTotal, generationTotal,
                success, failed, successRate, avgLatencyMs, userTotal, recent.items(), cuisines, trend);
        cacheService.putJson(cacheKey, overview, Duration.ofSeconds(cacheProperties.getStatsTtlSeconds()));
        return overview;
    }
}
