package com.recipeai.mapper;

import com.recipeai.domain.UserPreference;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PreferenceMapper {

    @Select("SELECT * FROM user_preference WHERE user_id = #{userId}")
    UserPreference findByUserId(@Param("userId") Long userId);

    @Insert("INSERT INTO user_preference (user_id, cuisine, taste, difficulty, meal_type, servings, "
            + "max_calories, max_minutes, dietary, avoid, extra, updated_at) VALUES (#{userId}, #{cuisine}, "
            + "#{taste}, #{difficulty}, #{mealType}, #{servings}, #{maxCalories}, #{maxMinutes}, "
            + "#{dietary}, #{avoid}, #{extra}, #{updatedAt})")
    int insert(UserPreference preference);

    @Update("UPDATE user_preference SET cuisine = #{cuisine}, taste = #{taste}, difficulty = #{difficulty}, "
            + "meal_type = #{mealType}, servings = #{servings}, max_calories = #{maxCalories}, "
            + "max_minutes = #{maxMinutes}, dietary = #{dietary}, avoid = #{avoid}, extra = #{extra}, "
            + "updated_at = #{updatedAt} WHERE user_id = #{userId}")
    int update(UserPreference preference);
}
