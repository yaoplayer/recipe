package com.recipeai.service;

import com.recipeai.config.CacheProperties;
import com.recipeai.domain.PromptTemplate;
import com.recipeai.dto.prompt.PromptUpdateRequest;
import com.recipeai.dto.prompt.PromptView;
import com.recipeai.llm.PromptDefaults;
import com.recipeai.mapper.PromptTemplateMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PromptService {

    private static final String ACTIVE_CACHE_KEY = "prompt:active";

    private final PromptTemplateMapper promptTemplateMapper;
    private final CacheService cacheService;
    private final CacheProperties cacheProperties;

    public PromptTemplate getActiveEntity() {
        // 每次生成都会读取生效提示词，缓存 10 分钟；管理员保存/恢复默认时主动失效。
        PromptTemplate cached = cacheService.getJson(ACTIVE_CACHE_KEY, PromptTemplate.class);
        if (cached != null) {
            return cached;
        }
        PromptTemplate template = promptTemplateMapper.findActive();
        if (template == null) {
            template = ensureDefault();
        }
        cacheService.putJson(ACTIVE_CACHE_KEY, template, Duration.ofSeconds(cacheProperties.getPromptTtlSeconds()));
        return template;
    }

    @Transactional
    public synchronized PromptTemplate ensureDefault() {
        PromptTemplate active = promptTemplateMapper.findActive();
        if (active != null) {
            return active;
        }
        LocalDateTime now = LocalDateTime.now();
        PromptTemplate template = new PromptTemplate();
        template.setName(PromptDefaults.NAME);
        template.setSystemPrompt(PromptDefaults.SYSTEM_PROMPT);
        template.setUserPromptTemplate(PromptDefaults.USER_PROMPT_TEMPLATE);
        template.setTemperature(new BigDecimal("0.70"));
        template.setMaxTokens(2200);
        template.setIsActive(1);
        template.setVersion(1);
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        promptTemplateMapper.insert(template);
        cacheService.putJson(ACTIVE_CACHE_KEY, template, Duration.ofSeconds(cacheProperties.getPromptTtlSeconds()));
        return template;
    }

    public PromptView getView() {
        return PromptView.from(getActiveEntity());
    }

    @Transactional
    public PromptView update(PromptUpdateRequest request) {
        PromptTemplate current = getActiveEntity();
        current.setName(request.name().trim());
        current.setSystemPrompt(request.systemPrompt().trim());
        current.setUserPromptTemplate(request.userPromptTemplate().trim());
        if (request.temperature() != null) {
            current.setTemperature(request.temperature());
        }
        if (request.maxTokens() != null) {
            current.setMaxTokens(request.maxTokens());
        }
        current.setIsActive(1);
        current.setVersion((current.getVersion() == null ? 1 : current.getVersion()) + 1);
        current.setUpdatedAt(LocalDateTime.now());
        promptTemplateMapper.update(current);
        cacheService.evict(ACTIVE_CACHE_KEY);
        return PromptView.from(promptTemplateMapper.findById(current.getId()));
    }

    @Transactional
    public PromptView reset() {
        PromptTemplate current = getActiveEntity();
        current.setName(PromptDefaults.NAME);
        current.setSystemPrompt(PromptDefaults.SYSTEM_PROMPT);
        current.setUserPromptTemplate(PromptDefaults.USER_PROMPT_TEMPLATE);
        current.setTemperature(new BigDecimal("0.70"));
        current.setMaxTokens(2200);
        current.setIsActive(1);
        current.setVersion((current.getVersion() == null ? 1 : current.getVersion()) + 1);
        current.setUpdatedAt(LocalDateTime.now());
        promptTemplateMapper.update(current);
        cacheService.evict(ACTIVE_CACHE_KEY);
        return PromptView.from(promptTemplateMapper.findById(current.getId()));
    }
}
