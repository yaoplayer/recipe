package com.recipeai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.config.CacheProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CacheServiceTest {

    @Test
    void disabledCacheNeverTouchesRedis() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        CacheProperties properties = new CacheProperties();
        properties.setEnabled(false);
        CacheService cache = new CacheService(redis, new ObjectMapper(), properties);

        cache.put("demo:key", "value", Duration.ofSeconds(5));

        assertThat(cache.isEnabled()).isFalse();
        assertThat(cache.get("demo:key")).isNull();
        assertThat(cache.version("demo:ver")).isZero();
        assertThat(cache.increment("demo:ver")).isEqualTo(-1);
        assertThat(cache.isAvailable()).isFalse();
        verifyNoInteractions(redis);
    }

    @Test
    void redisFailureDegradesWithoutBreakingCallers() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("redis down"));
        CacheProperties properties = new CacheProperties();
        properties.setEnabled(true);
        CacheService cache = new CacheService(redis, new ObjectMapper(), properties);

        assertThat(cache.get("demo:key")).isNull();
        cache.put("demo:key", "value", Duration.ofSeconds(5));
        cache.evict("demo:key");
        assertThat(cache.increment("demo:ver")).isEqualTo(-1);
        assertThat(cache.isDegraded()).isTrue();
    }
}
