package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.common.UserContext;
import com.recipeai.dto.generation.GenerationOutcome;
import com.recipeai.dto.revision.RecipeOriginView;
import com.recipeai.dto.revision.RecipeVersionsView;
import com.recipeai.dto.revision.RevisionRequest;
import com.recipeai.service.RevisionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recipes")
@RequiredArgsConstructor
public class RecipeRevisionController {

    private final RevisionService revisionService;

    @PostMapping("/{id}/revise")
    public ApiResponse<GenerationOutcome> revise(@PathVariable Long id,
                                                 @Valid @RequestBody RevisionRequest request) {
        return ApiResponse.ok(revisionService.revise(UserContext.currentUser().getId(), id,
                request.instruction(), request.lang()));
    }

    @GetMapping("/{id}/origin")
    public ApiResponse<RecipeOriginView> origin(@PathVariable Long id) {
        return ApiResponse.ok(revisionService.getOrigin(id));
    }

    @GetMapping("/{id}/versions")
    public ApiResponse<RecipeVersionsView> versions(@PathVariable Long id) {
        return ApiResponse.ok(revisionService.getVersions(id));
    }
}
