package com.recipeai.service;

import com.recipeai.common.BusinessException;
import com.recipeai.common.UserContext;
import com.recipeai.domain.Recipe;
import com.recipeai.domain.RecipeComment;
import com.recipeai.domain.User;
import com.recipeai.dto.recipe.RecipeCard;
import com.recipeai.dto.social.CommentView;
import com.recipeai.dto.social.FollowResult;
import com.recipeai.dto.social.UserProfileView;
import com.recipeai.mapper.FollowMapper;
import com.recipeai.mapper.RecipeCommentMapper;
import com.recipeai.mapper.RecipeMapper;
import com.recipeai.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 社区互动：评论、关注与个人主页。点赞在 RecipeService.toggleLike。 */
@Service
@RequiredArgsConstructor
public class SocialService {

    private final RecipeMapper recipeMapper;
    private final RecipeCommentMapper commentMapper;
    private final FollowMapper followMapper;
    private final UserMapper userMapper;
    private final RecipeService recipeService;
    private final CacheService cacheService;

    public List<CommentView> listComments(Long recipeId, Long viewerId) {
        requireRecipe(recipeId);
        boolean admin = UserContext.isAdmin();
        List<CommentView> views = new ArrayList<>();
        for (RecipeComment comment : commentMapper.findByRecipe(recipeId)) {
            views.add(toView(comment, viewerId, admin));
        }
        return views;
    }

    @Transactional
    public CommentView addComment(Long recipeId, Long userId, String rawContent) {
        requireRecipe(recipeId);
        String content = rawContent == null ? "" : rawContent.trim();
        if (content.isEmpty()) {
            throw new BusinessException("评论内容不能为空");
        }
        if (content.length() > 500) {
            throw new BusinessException("评论不能超过 500 个字");
        }
        RecipeComment comment = new RecipeComment();
        comment.setRecipeId(recipeId);
        comment.setUserId(userId);
        comment.setContent(content);
        comment.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(comment);
        cacheService.bumpVersion("recipe:ver:" + recipeId);
        User user = userMapper.findById(userId);
        comment.setNickname(user == null ? "厨友" : user.getNickname());
        comment.setRole(user == null ? "USER" : user.getRole());
        return toView(comment, userId, UserContext.isAdmin());
    }

    public void deleteComment(Long commentId, Long userId) {
        RecipeComment comment = commentMapper.findById(commentId);
        if (comment == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "评论不存在或已经被删除");
        }
        if (!userId.equals(comment.getUserId()) && !UserContext.isAdmin()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只能删除自己的评论");
        }
        commentMapper.deleteById(commentId);
        cacheService.bumpVersion("recipe:ver:" + comment.getRecipeId());
    }

    /** 关注 / 取消关注：同样使用“先插入、冲突即删除”的并发安全切换。 */
    @Transactional
    public FollowResult toggleFollow(Long followerId, Long followeeId) {
        if (followerId.equals(followeeId)) {
            throw new BusinessException("不能关注自己");
        }
        if (userMapper.findById(followeeId) == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "该厨友不存在");
        }
        boolean following;
        try {
            followMapper.insert(followerId, followeeId, LocalDateTime.now());
            following = true;
        } catch (DuplicateKeyException e) {
            followMapper.delete(followerId, followeeId);
            following = false;
        }
        return new FollowResult(following, followMapper.countFollowers(followeeId));
    }

    public UserProfileView profile(Long userId, Long viewerId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "该厨友不存在");
        }
        int recipeCount = (int) recipeMapper.countPublishedByOwner(userId);
        int followerCount = followMapper.countFollowers(userId);
        int followingCount = followMapper.countFollowing(userId);
        boolean following = viewerId != null && !viewerId.equals(userId) && followMapper.exists(viewerId, userId) > 0;
        List<RecipeCard> recipes = recipeService.cardsOfOwner(userId, viewerId, 24);
        return new UserProfileView(user.getId(), user.getNickname(), user.getRole(), user.getCreatedAt(),
                recipeCount, followerCount, followingCount, following,
                viewerId != null && viewerId.equals(userId), recipes);
    }

    private void requireRecipe(Long recipeId) {
        Recipe recipe = recipeMapper.findById(recipeId);
        if (recipe == null || !"PUBLISHED".equals(recipe.getStatus())) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "菜谱不存在或已被删除");
        }
    }

    private CommentView toView(RecipeComment comment, Long viewerId, boolean admin) {
        boolean canDelete = admin || (viewerId != null && viewerId.equals(comment.getUserId()));
        return new CommentView(comment.getId(), comment.getUserId(),
                comment.getNickname() == null ? "厨友" : comment.getNickname(), comment.getRole(),
                comment.getContent(), comment.getCreatedAt(), canDelete);
    }
}
