package com.recipeai.domain;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class Recipe {
    private Long id;
    private String title;
    private String summary;
    private String cuisine;
    private String difficulty;
    private Integer prepMinutes;
    private Integer cookMinutes;
    private Integer servings;
    private Integer caloriesPerServing;
    private BigDecimal proteinPerServing;
    private BigDecimal fatPerServing;
    private BigDecimal carbsPerServing;
    /** 逗号分隔的标签，对外输出时转换为 List。 */
    private String tags;
    /** 换行分隔的小贴士，对外输出时转换为 List。 */
    private String tips;
    private String source;
    private String aiModel;
    private Long ownerId;
    private Integer favoriteCount;
    private Integer viewCount;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 以下字段来自关联查询 / 子查询，不属于 recipe 表。 */
    private String ownerName;
    private Boolean favorited;
    private Boolean liked;
    private Integer likeCount;
    private Integer commentCount;
}
