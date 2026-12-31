package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.config.LlmProperties;
import com.recipeai.llm.LlmClient;
import com.recipeai.service.CacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private final LlmClient llmClient;
    private final LlmProperties llmProperties;
    private final CacheService cacheService;
    private final DataSource dataSource;

    @GetMapping
    public ApiResponse<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("app", "recipe-ai");
        data.put("llmProvider", llmClient.provider());
        data.put("mock", "mock".equals(llmClient.provider()));
        data.put("model", "mock".equals(llmClient.provider()) ? "mock-chef-v1" : llmProperties.getModel());
        data.put("database", databaseProduct());
        data.put("cacheEnabled", cacheService.isEnabled());
        data.put("cacheProvider", cacheService.isEnabled() ? "redis" : "disabled");
        data.put("cacheAvailable", cacheService.isAvailable());
        data.put("cacheDegraded", cacheService.isDegraded());
        data.put("cacheHits", cacheService.hits());
        data.put("cacheMisses", cacheService.misses());
        data.put("time", LocalDateTime.now().toString());
        return ApiResponse.ok(data);
    }

    private String databaseProduct() {
        try (Connection connection = dataSource.getConnection()) {
            String product = connection.getMetaData().getDatabaseProductName();
            return product == null ? "unknown" : product;
        } catch (Exception e) {
            log.debug("读取数据库类型失败：{}", e.getMessage());
            return "unknown";
        }
    }
}
