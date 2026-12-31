package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.common.PageResult;
import com.recipeai.common.UserContext;
import com.recipeai.dto.recipe.FavoriteResult;
import com.recipeai.dto.recipe.RecipeCard;
import com.recipeai.dto.recipe.RecipeDetail;
import com.recipeai.dto.recipe.RecipeRequest;
import com.recipeai.dto.recipe.SimilarRecipeView;
import com.recipeai.service.RecipeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/recipes")
@RequiredArgsConstructor
public class RecipeController {

    private final RecipeService recipeService;

    @GetMapping
    public ApiResponse<PageResult<RecipeCard>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String cuisine,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "false") boolean favoriteOnly,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "latest") String sort) {
        Long userId = UserContext.currentUser().getId();
        return ApiResponse.ok(recipeService.list(userId, page, size, keyword, cuisine, difficulty, tag,
                favoriteOnly, mine, sort));
    }

    @GetMapping("/{id}")
    public ApiResponse<RecipeDetail> detail(@PathVariable Long id) {
        return ApiResponse.ok(recipeService.detail(id, UserContext.currentUser().getId()));
    }

    @PostMapping
    public ApiResponse<RecipeDetail> create(@Valid @RequestBody RecipeRequest request) {
        return ApiResponse.ok(recipeService.createRecipe(UserContext.currentUser().getId(), request,
                "MANUAL", null));
    }

    @PutMapping("/{id}")
    public ApiResponse<RecipeDetail> update(@PathVariable Long id,
                                            @Valid @RequestBody RecipeRequest request) {
        return ApiResponse.ok(recipeService.updateRecipe(id, UserContext.currentUser().getId(), request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        recipeService.deleteRecipe(id, UserContext.currentUser().getId());
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/favorite")
    public ApiResponse<FavoriteResult> toggleFavorite(@PathVariable Long id) {
        return ApiResponse.ok(recipeService.toggleFavorite(UserContext.currentUser().getId(), id));
    }

    @GetMapping("/{id}/similar")
    public ApiResponse<List<SimilarRecipeView>> similar(@PathVariable Long id,
                                                       @RequestParam(defaultValue = "4") int limit) {
        return ApiResponse.ok(recipeService.similar(id, UserContext.currentUser().getId(), limit));
    }

    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        String markdown = recipeService.exportMarkdown(id, UserContext.currentUser().getId());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "markdown", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("recipe-" + id + ".md", StandardCharsets.UTF_8).build());
        headers.setCacheControl("no-store");
        return new ResponseEntity<>(markdown.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }
}
