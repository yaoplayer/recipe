package com.recipeai.mapper;

import com.recipeai.domain.RecipeStep;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface StepMapper {

    @Insert("<script>"
            + "INSERT INTO recipe_step (recipe_id, step_no, action, duration_minutes, sort_order) VALUES "
            + "<foreach collection='items' item='it' separator=','>"
            + "(#{it.recipeId}, #{it.stepNo}, #{it.action}, #{it.durationMinutes}, #{it.sortOrder})"
            + "</foreach>"
            + "</script>")
    int insertBatch(@Param("items") List<RecipeStep> items);

    @Select("SELECT * FROM recipe_step WHERE recipe_id = #{recipeId} ORDER BY step_no, id")
    List<RecipeStep> findByRecipeId(@Param("recipeId") Long recipeId);

    @Delete("DELETE FROM recipe_step WHERE recipe_id = #{recipeId}")
    int deleteByRecipeId(@Param("recipeId") Long recipeId);
}
