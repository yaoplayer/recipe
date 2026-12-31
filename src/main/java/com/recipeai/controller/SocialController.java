package com.recipeai.controller;

import com.recipeai.common.ApiResponse;
import com.recipeai.common.PageResult;
import com.recipeai.common.UserContext;
import com.recipeai.dto.recipe.RecipeCard;
import com.recipeai.dto.social.CommentRequest;
import com.recipeai.dto.social.CommentView;
import com.recipeai.dto.social.FollowResult;
import com.recipeai.dto.social.LikeResult;
import com.recipeai.dto.social.UserProfileView;
import com.recipeai.service.RecipeService;
import com.recipeai.service.SocialService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 社区互动：点赞、评论、关注、个人主页与关注动态。 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SocialController {

    private final RecipeService recipeService;
    private final SocialService socialService;

    @PostMapping("/recipes/{id}/like")
    public ApiResponse<LikeResult> like(@PathVariable Long id) {
        return ApiResponse.ok(recipeService.toggleLike(UserContext.currentUser().getId(), id));
    }

    @GetMapping("/recipes/{id}/comments")
    public ApiResponse<List<CommentView>> comments(@PathVariable Long id) {
        // 游客可浏览评论；viewerId 为 null 时仅不标记"我点过赞"。
        return ApiResponse.ok(socialService.listComments(id, UserContext.currentUserIdOrNull()));
    }

    @PostMapping("/recipes/{id}/comments")
    public ApiResponse<CommentView> addComment(@PathVariable Long id,
                                               @Valid @RequestBody CommentRequest request) {
        return ApiResponse.ok(socialService.addComment(id, UserContext.currentUser().getId(),
                request.content()));
    }

    @DeleteMapping("/comments/{id}")
    public ApiResponse<Void> deleteComment(@PathVariable Long id) {
        socialService.deleteComment(id, UserContext.currentUser().getId());
        return ApiResponse.ok();
    }

    @PostMapping("/users/{id}/follow")
    public ApiResponse<FollowResult> follow(@PathVariable Long id) {
        return ApiResponse.ok(socialService.toggleFollow(UserContext.currentUser().getId(), id));
    }

    @GetMapping("/users/{id}/profile")
    public ApiResponse<UserProfileView> profile(@PathVariable Long id) {
        return ApiResponse.ok(socialService.profile(id, UserContext.currentUserIdOrNull()));
    }

    @GetMapping("/community/feed")
    public ApiResponse<PageResult<RecipeCard>> feed(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "false") boolean following) {
        return ApiResponse.ok(recipeService.communityFeed(UserContext.currentUserIdOrNull(),
                following, page, size));
    }
}
