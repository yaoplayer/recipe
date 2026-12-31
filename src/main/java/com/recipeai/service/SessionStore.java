package com.recipeai.service;

import com.recipeai.config.CacheProperties;
import com.recipeai.domain.UserToken;
import com.recipeai.mapper.TokenMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 登录会话存储：MySQL 的 user_token 表是持久化的事实来源，Redis 缓存 token 摘要 -> 用户 ID，
 * 让每个 API 请求不必都查库。Redis 丢失或不可用时自动回源 user_token 并回填缓存。
 */
@Service
@RequiredArgsConstructor
public class SessionStore {

    private final CacheService cache;
    private final CacheProperties cacheProperties;
    private final TokenMapper tokenMapper;

    public record SessionInfo(Long userId, LocalDateTime expiresAt) {
    }

    /** 查询会话；先查 Redis，未命中再查 user_token 并回填。 */
    public SessionInfo resolve(String tokenHash) {
        String logicalKey = sessionKey(tokenHash);
        String cached = cache.get(logicalKey);
        if (cached != null) {
            String[] parts = cached.split(":", 2);
            if (parts.length == 2) {
                try {
                    long userId = Long.parseLong(parts[0]);
                    LocalDateTime expiresAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(parts[1])),
                            ZoneId.systemDefault());
                    return new SessionInfo(userId, expiresAt);
                } catch (NumberFormatException e) {
                    cache.evict(logicalKey);
                }
            } else {
                cache.evict(logicalKey);
            }
        }
        UserToken token = tokenMapper.findByToken(tokenHash);
        if (token == null) {
            return null;
        }
        cacheSession(tokenHash, token.getUserId(), token.getExpiresAt());
        return new SessionInfo(token.getUserId(), token.getExpiresAt());
    }

    /** 登录/注册签发 token 后写入 Redis，TTL 与 token 剩余有效期一致（并受 session-ttl-seconds 上限约束）。 */
    public void cacheSession(String tokenHash, Long userId, LocalDateTime expiresAt) {
        if (userId == null || expiresAt == null) {
            return;
        }
        long remainingMillis = Duration.between(LocalDateTime.now(), expiresAt).toMillis();
        if (remainingMillis <= 0) {
            return;
        }
        long ttlSeconds = Math.max(1, Math.min(remainingMillis / 1000, cacheProperties.getSessionTtlSeconds()));
        long expiresEpochMilli = expiresAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        cache.put(sessionKey(tokenHash), userId + ":" + expiresEpochMilli, Duration.ofSeconds(ttlSeconds));
    }

    /** 删除会话：同时清理 MySQL 与 Redis，用于退出登录和过期 token 清理。 */
    public void delete(String tokenHash) {
        tokenMapper.deleteByToken(tokenHash);
        cache.evict(sessionKey(tokenHash));
    }

    private String sessionKey(String tokenHash) {
        return "auth:session:" + tokenHash;
    }
}
