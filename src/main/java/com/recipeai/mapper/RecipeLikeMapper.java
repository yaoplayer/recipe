package com.recipeai.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RecipeLikeMapper {

    @Insert("INSERT INTO recipe_like (user_id, recipe_id, created_at) VALUES (#{userId}, #{recipeId}, #{createdAt})")
    int insert(@Param("userId") Long userId, @Param("recipeId") Long recipeId,
               @Param("createdAt") java.time.LocalDateTime createdAt);

    @Delete("DELETE FROM recipe_like WHERE user_id = #{userId} AND recipe_id = #{recipeId}")
    int delete(@Param("userId") Long userId, @Param("recipeId") Long recipeId);

    @Delete("DELETE FROM recipe_like WHERE recipe_id = #{recipeId}")
    int deleteByRecipe(@Param("recipeId") Long recipeId);

    @Select("SELECT COUNT(*) FROM recipe_like WHERE recipe_id = #{recipeId}")
    int countByRecipe(@Param("recipeId") Long recipeId);
}
