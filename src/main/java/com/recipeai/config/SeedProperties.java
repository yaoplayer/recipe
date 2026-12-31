package com.recipeai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app.seed")
public class SeedProperties {
    private boolean enabled = true;
}
