package com.recipeai.config;

import com.recipeai.common.PasswordHasher;
import com.recipeai.domain.User;
import com.recipeai.llm.MockRecipeLibrary;
import com.recipeai.mapper.RecipeMapper;
import com.recipeai.mapper.SeedRecipeMapper;
import com.recipeai.mapper.UserMapper;
import com.recipeai.service.PromptService;
import com.recipeai.service.RecipeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final SeedProperties seedProperties;
    private final UserMapper userMapper;
    private final RecipeMapper recipeMapper;
    private final SeedRecipeMapper seedRecipeMapper;
    private final PromptService promptService;
    private final RecipeService recipeService;

    @Override
    public void run(ApplicationArguments args) {
        promptService.ensureDefault();
        if (!seedProperties.isEnabled()) {
            return;
        }
        User admin = ensureUser("admin", "admin123", "系统管理员", "ADMIN");
        ensureUser("demo", "demo123", "小厨同学", "USER");
        seedMissingBlueprints(admin.getId());
        log.info("演示账号：admin / admin123（管理员），demo / demo123（普通用户）");
    }

    /**
     * 增量补齐示例菜谱：新库写入全部蓝图；旧库只补台账中没有、且当前菜谱库中也不存在的新示例。
     * 已经由用户删除的示例仍在台账中，因此不会因为重启而被重新加回来。
     */
    private void seedMissingBlueprints(Long adminId) {
        Set<String> existingTitles = new HashSet<>(recipeMapper.findPublishedTitles());
        Set<String> seededTitles = new HashSet<>(seedRecipeMapper.findSeedTitles());
        int added = 0;
        for (MockRecipeLibrary.Blueprint blueprint : MockRecipeLibrary.blueprints()) {
            String title = blueprint.recipe().title();
            if (seededTitles.contains(title)) {
                continue;
            }
            Long recipeId = null;
            if (!existingTitles.contains(title)) {
                recipeId = recipeService.createRecipe(adminId, RecipeService.fromGenerated(blueprint.recipe()),
                        "SEED", null).id();
                existingTitles.add(title);
                added++;
            }
            // 旧版本写入的示例没有台账记录：登记为已处理，避免重复插入或把用户删掉的示例重新加回来。
            seedRecipeMapper.insert(title, recipeId);
            seededTitles.add(title);
        }
        if (added > 0) {
            log.info("已写入或补充 {} 道精选示例菜谱，示例菜谱共 {} 道", added, MockRecipeLibrary.blueprints().size());
        }
    }

    private User ensureUser(String username, String rawPassword, String nickname, String role) {
        User existing = userMapper.findByUsername(username);
        if (existing != null) {
            return existing;
        }
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(PasswordHasher.hash(rawPassword));
        user.setNickname(nickname);
        user.setRole(role);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);
        return user;
    }
}
