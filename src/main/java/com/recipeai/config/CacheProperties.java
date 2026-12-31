package com.recipeai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Redis 缓存相关配置，前缀 app.cache。Redis 未启动时所有操作自动降级为直接读 MySQL。 */
@Data
@ConfigurationProperties(prefix = "app.cache")
public class CacheProperties {
    /** 是否启用 Redis 缓存；测试与纯离线演示可设为 false。 */
    private boolean enabled = true;
    /** 所有 Redis key 的统一前缀，便于区分环境与清理。 */
    private String keyPrefix = "shiwu:";
    /** 菜谱详情缓存时间（秒）。 */
    private long detailTtlSeconds = 180;
    /** 工作台统计缓存时间（秒）。 */
    private long statsTtlSeconds = 60;
    /** 生效中的写作提示词缓存时间（秒）。 */
    private long promptTtlSeconds = 600;
    /** 登录会话缓存时间上限（秒），实际取 token 剩余有效期。 */
    private long sessionTtlSeconds = 604800;
}
