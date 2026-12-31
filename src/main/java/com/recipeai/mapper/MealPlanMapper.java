package com.recipeai.mapper;

import com.recipeai.domain.MealPlan;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface MealPlanMapper {

    @Insert("INSERT INTO meal_plan (user_id, name, start_date, days, servings, target_calories, cuisine, "
            + "dietary, avoid, created_at) VALUES (#{userId}, #{name}, #{startDate}, #{days}, #{servings}, "
            + "#{targetCalories}, #{cuisine}, #{dietary}, #{avoid}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(MealPlan plan);

    @Select("SELECT * FROM meal_plan WHERE id = #{id}")
    MealPlan findById(@Param("id") Long id);

    @Select("SELECT * FROM meal_plan WHERE user_id = #{userId} ORDER BY id DESC LIMIT #{limit}")
    List<MealPlan> findByUser(@Param("userId") Long userId, @Param("limit") int limit);

    @Delete("DELETE FROM meal_plan WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
