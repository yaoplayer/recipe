package com.recipeai.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RecipeComment {
    private Long id;
    private Long recipeId;
    private Long userId;
    private String content;
    private LocalDateTime createdAt;

    /** 关联查询得到的评论者信息，不存库。 */
    private String nickname;
    private String role;
}
