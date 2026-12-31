package com.recipeai.mapper;

import com.recipeai.domain.MealPlanItem;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface MealPlanItemMapper {

    @Insert("<script>"
            + "INSERT INTO meal_plan_item (plan_id, day_no, meal_date, meal_type, recipe_id, servings, sort_order) VALUES "
            + "<foreach collection='items' item='it' separator=','>"
            + "(#{it.planId}, #{it.dayNo}, #{it.mealDate}, #{it.mealType}, #{it.recipeId}, #{it.servings}, #{it.sortOrder})"
            + "</foreach>"
            + "</script>")
    int insertBatch(@Param("items") List<MealPlanItem> items);

    @Select("SELECT * FROM meal_plan_item WHERE plan_id = #{planId} ORDER BY day_no, sort_order, id")
    List<MealPlanItem> findByPlanId(@Param("planId") Long planId);

    @Update("UPDATE meal_plan_item SET recipe_id = #{recipeId} WHERE id = #{id}")
    int updateRecipe(@Param("id") Long id, @Param("recipeId") Long recipeId);

    @Delete("DELETE FROM meal_plan_item WHERE plan_id = #{planId}")
    int deleteByPlanId(@Param("planId") Long planId);
}
