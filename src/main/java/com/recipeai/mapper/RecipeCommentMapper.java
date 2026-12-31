package com.recipeai.mapper;

import com.recipeai.domain.RecipeComment;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface RecipeCommentMapper {

    @Insert("INSERT INTO recipe_comment (recipe_id, user_id, content, created_at) "
            + "VALUES (#{recipeId}, #{userId}, #{content}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RecipeComment comment);

    @Select("SELECT c.*, u.nickname AS nickname, u.role AS role FROM recipe_comment c "
            + "JOIN sys_user u ON u.id = c.user_id WHERE c.recipe_id = #{recipeId} "
            + "ORDER BY c.id DESC LIMIT 100")
    List<RecipeComment> findByRecipe(@Param("recipeId") Long recipeId);

    @Select("SELECT c.*, u.nickname AS nickname, u.role AS role FROM recipe_comment c "
            + "JOIN sys_user u ON u.id = c.user_id WHERE c.id = #{id}")
    RecipeComment findById(@Param("id") Long id);

    @Delete("DELETE FROM recipe_comment WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    @Delete("DELETE FROM recipe_comment WHERE recipe_id = #{recipeId}")
    int deleteByRecipe(@Param("recipeId") Long recipeId);

    @Select("SELECT COUNT(*) FROM recipe_comment WHERE recipe_id = #{recipeId}")
    int countByRecipe(@Param("recipeId") Long recipeId);
}
