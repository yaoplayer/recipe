package com.recipeai.mapper;

import com.recipeai.domain.RecipeIngredient;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IngredientMapper {

    @Insert("<script>"
            + "INSERT INTO recipe_ingredient (recipe_id, name, amount, unit, note, sort_order) VALUES "
            + "<foreach collection='items' item='it' separator=','>"
            + "(#{it.recipeId}, #{it.name}, #{it.amount}, #{it.unit}, #{it.note}, #{it.sortOrder})"
            + "</foreach>"
            + "</script>")
    int insertBatch(@Param("items") List<RecipeIngredient> items);

    @Select("SELECT * FROM recipe_ingredient WHERE recipe_id = #{recipeId} ORDER BY sort_order, id")
    List<RecipeIngredient> findByRecipeId(@Param("recipeId") Long recipeId);

    @Delete("DELETE FROM recipe_ingredient WHERE recipe_id = #{recipeId}")
    int deleteByRecipeId(@Param("recipeId") Long recipeId);
}
