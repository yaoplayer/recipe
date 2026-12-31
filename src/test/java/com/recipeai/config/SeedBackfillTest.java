package com.recipeai.config;

import com.recipeai.domain.User;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.dto.recipe.RecipeRequest;
import com.recipeai.llm.MockRecipeLibrary;
import com.recipeai.mapper.RecipeMapper;
import com.recipeai.mapper.SeedRecipeMapper;
import com.recipeai.mapper.UserMapper;
import com.recipeai.service.PromptService;
import com.recipeai.service.RecipeService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.ApplicationArguments;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SeedBackfillTest {

    private record Fixture(DataInitializer initializer, RecipeService recipeService, SeedRecipeMapper seedMapper) {
    }

    private Fixture fixture(Set<String> existingTitles, Set<String> ledgerTitles) {
        SeedProperties properties = new SeedProperties();
        properties.setEnabled(true);
        UserMapper userMapper = mock(UserMapper.class);
        User admin = user(1L, "admin", "ADMIN");
        User demo = user(2L, "demo", "USER");
        when(userMapper.findByUsername("admin")).thenReturn(admin);
        when(userMapper.findByUsername("demo")).thenReturn(demo);

        RecipeMapper recipeMapper = mock(RecipeMapper.class);
        when(recipeMapper.findPublishedTitles()).thenReturn(new ArrayList<>(existingTitles));
        SeedRecipeMapper seedMapper = mock(SeedRecipeMapper.class);
        when(seedMapper.findSeedTitles()).thenReturn(new ArrayList<>(ledgerTitles));
        PromptService promptService = mock(PromptService.class);
        RecipeService recipeService = mock(RecipeService.class);
        AtomicLong ids = new AtomicLong(1000);
        when(recipeService.createRecipe(anyLong(), any(RecipeRequest.class), anyString(), any()))
                .thenAnswer(invocation -> {
                    RecipeRequest request = invocation.getArgument(1);
                    return detail(ids.incrementAndGet(), request.title());
                });
        DataInitializer initializer = new DataInitializer(properties, userMapper, recipeMapper,
                seedMapper, promptService, recipeService);
        return new Fixture(initializer, recipeService, seedMapper);
    }

    private static User user(Long id, String username, String role) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setNickname(username);
        user.setRole(role);
        return user;
    }

    private static RecipeDetail detail(Long id, String title) {
        return new RecipeDetail(id, title, "summary", "家常菜", "简单", 0, 0, 0, 2,
                null, null, null, null, List.of(), List.of(), "SEED", null, 1L, "系统管理员",
                false, 0, 0, false, List.of(), List.of(), null, null, null, 0, false, 0, List.of());
    }

    private Set<String> oldTitles() {
        return MockRecipeLibrary.blueprints().stream().limit(21)
                .map(item -> item.recipe().title()).collect(Collectors.toSet());
    }

    private Set<String> allTitles() {
        return MockRecipeLibrary.blueprints().stream()
                .map(item -> item.recipe().title()).collect(Collectors.toSet());
    }

    @Test
    void backfillsOnlyTheNewExamplesIntoAnOldDatabase() throws Exception {
        Fixture fixture = fixture(oldTitles(), Set.of());

        fixture.initializer().run(mock(ApplicationArguments.class));

        ArgumentCaptor<RecipeRequest> requests = ArgumentCaptor.forClass(RecipeRequest.class);
        verify(fixture.recipeService(), times(18)).createRecipe(eq(1L), requests.capture(), eq("SEED"), isNull());
        Set<String> newTitles = MockRecipeLibrary.blueprints().stream().skip(21)
                .map(item -> item.recipe().title()).collect(Collectors.toSet());
        assertThat(requests.getAllValues().stream().map(RecipeRequest::title).collect(Collectors.toSet()))
                .containsExactlyInAnyOrderElementsOf(newTitles);

        // 旧示例只补台账记录（recipeId 为 null），新示例补菜谱并写入 id。
        verify(fixture.seedMapper()).insert(eq("番茄牛腩"), isNull());
        verify(fixture.seedMapper()).insert(eq("剁椒鱼头"), anyLong());
        ArgumentCaptor<String> ledgerTitles = ArgumentCaptor.forClass(String.class);
        verify(fixture.seedMapper(), times(39)).insert(ledgerTitles.capture(), nullable(Long.class));
        assertThat(new HashSet<>(ledgerTitles.getAllValues())).containsExactlyInAnyOrderElementsOf(allTitles());
    }

    @Test
    void freshDatabaseSeedsTheWholeLibraryOnce() throws Exception {
        Fixture fixture = fixture(Set.of(), Set.of());

        fixture.initializer().run(mock(ApplicationArguments.class));

        verify(fixture.recipeService(), times(39)).createRecipe(eq(1L), any(RecipeRequest.class), eq("SEED"), isNull());
        verify(fixture.seedMapper(), times(39)).insert(anyString(), nullable(Long.class));
    }

    @Test
    void secondStartupNeitherDuplicatesNorRestoresDeletedExamples() throws Exception {
        Set<String> existingWithoutOne = new HashSet<>(allTitles());
        existingWithoutOne.remove("番茄炒蛋");
        Fixture fixture = fixture(existingWithoutOne, allTitles());

        fixture.initializer().run(mock(ApplicationArguments.class));

        verify(fixture.recipeService(), never()).createRecipe(anyLong(), any(RecipeRequest.class), anyString(), any());
        verify(fixture.seedMapper(), never()).insert(anyString(), nullable(Long.class));
    }
}
