package com.recipeai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.config.CacheProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Redis 缓存的统一入口（StringRedisTemplate + JSON 序列化）。
 * 设计原则：缓存是加速层而不是数据源——任何 Redis 连接异常都被捕获并降级为直接读 MySQL，
 * 只记录一次告警日志，不影响登录、菜谱、餐单等主流程。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final CacheProperties properties;

    private final AtomicLong hits = new AtomicLong();
    private final AtomicLong misses = new AtomicLong();
    private volatile boolean degraded = false;

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    public boolean isDegraded() {
        return degraded;
    }

    public long hits() {
        return hits.get();
    }

    public long misses() {
        return misses.get();
    }

    /** 给逻辑 key 加统一前缀。 */
    public String key(String logicalKey) {
        return properties.getKeyPrefix() + logicalKey;
    }

    /** Redis PING，用于健康检查；未启用或不可达时返回 false。 */
    public boolean isAvailable() {
        if (!isEnabled()) {
            return false;
        }
        try {
            String reply = redis.execute((org.springframework.data.redis.core.RedisCallback<String>) connection -> connection.ping());
            degraded = false;
            return "PONG".equalsIgnoreCase(reply);
        } catch (Exception e) {
            return false;
        }
    }

    public String get(String logicalKey) {
        if (!isEnabled()) {
            return null;
        }
        try {
            String value = redis.opsForValue().get(key(logicalKey));
            if (value == null) {
                misses.incrementAndGet();
            } else {
                hits.incrementAndGet();
            }
            degraded = false;
            return value;
        } catch (Exception e) {
            onFailure("GET", logicalKey, e);
            return null;
        }
    }

    public void put(String logicalKey, String value, Duration ttl) {
        if (!isEnabled() || value == null) {
            return;
        }
        try {
            if (ttl == null || ttl.isZero() || ttl.isNegative()) {
                redis.opsForValue().set(key(logicalKey), value);
            } else {
                redis.opsForValue().set(key(logicalKey), value, ttl);
            }
            degraded = false;
        } catch (Exception e) {
            onFailure("SET", logicalKey, e);
        }
    }

    public void evict(String logicalKey) {
        if (!isEnabled()) {
            return;
        }
        try {
            redis.delete(key(logicalKey));
            degraded = false;
        } catch (Exception e) {
            onFailure("DEL", logicalKey, e);
        }
    }

    /** 自增计数（用于版本号），失败时返回 -1。 */
    public long increment(String logicalKey) {
        if (!isEnabled()) {
            return -1;
        }
        try {
            Long value = redis.opsForValue().increment(key(logicalKey));
            degraded = false;
            return value == null ? -1 : value;
        } catch (Exception e) {
            onFailure("INCR", logicalKey, e);
            return -1;
        }
    }

    /** 版本号递增：让带旧版本号的缓存 key 立即失效（旧 key 由 TTL 自然过期，避免 SCAN/DEL 大 key 集合）。 */
    public void bumpVersion(String versionLogicalKey) {
        increment(versionLogicalKey);
    }

    /** 读取当前版本号，不存在或 Redis 不可用时返回 0。 */
    public long version(String versionLogicalKey) {
        String value = get(versionLogicalKey);
        if (value == null) {
            return 0;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public <T> T getJson(String logicalKey, Class<T> type) {
        String raw = get(logicalKey);
        if (raw == null) {
            return null;
        }
        try {
            return objectMapper.readValue(raw, type);
        } catch (Exception e) {
            log.warn("缓存内容反序列化失败，按未命中处理：key={}，原因={}", logicalKey, e.getMessage());
            evict(logicalKey);
            return null;
        }
    }

    public void putJson(String logicalKey, Object value, Duration ttl) {
        if (!isEnabled() || value == null) {
            return;
        }
        try {
            put(logicalKey, objectMapper.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.warn("缓存序列化失败，跳过写入：key={}，原因={}", logicalKey, e.getMessage());
        }
    }

    private void onFailure(String op, String logicalKey, Exception e) {
        boolean first = !degraded;
        degraded = true;
        if (first) {
            log.warn("Redis {} 失败，已自动降级为直接读 MySQL（key={}，原因={}）",
                    op, logicalKey, e.getClass().getSimpleName());
        }
    }
}
