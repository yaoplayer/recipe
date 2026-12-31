package com.recipeai.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface FavoriteMapper {

    @Insert("INSERT INTO favorite (user_id, recipe_id, created_at) "
            + "VALUES (#{userId}, #{recipeId}, #{createdAt})")
    int insert(@Param("userId") Long userId, @Param("recipeId") Long recipeId,
               @Param("createdAt") LocalDateTime createdAt);

    @Delete("DELETE FROM favorite WHERE user_id = #{userId} AND recipe_id = #{recipeId}")
    int delete(@Param("userId") Long userId, @Param("recipeId") Long recipeId);

    @Select("SELECT COUNT(*) FROM favorite WHERE recipe_id = #{recipeId}")
    int countByRecipe(@Param("recipeId") Long recipeId);

    @Select("SELECT COUNT(*) FROM favorite WHERE user_id = #{userId}")
    long countByUser(@Param("userId") Long userId);

    @Delete("DELETE FROM favorite WHERE recipe_id = #{recipeId}")
    int deleteByRecipe(@Param("recipeId") Long recipeId);
}
