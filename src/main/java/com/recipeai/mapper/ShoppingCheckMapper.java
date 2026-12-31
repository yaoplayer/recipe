package com.recipeai.mapper;

import com.recipeai.domain.ShoppingCheck;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ShoppingCheckMapper {

    @Select("SELECT * FROM shopping_check WHERE plan_id = #{planId}")
    List<ShoppingCheck> findByPlanId(@Param("planId") Long planId);

    @Select("SELECT * FROM shopping_check WHERE plan_id = #{planId} AND item_key = #{itemKey}")
    ShoppingCheck findOne(@Param("planId") Long planId, @Param("itemKey") String itemKey);

    @Insert("INSERT INTO shopping_check (plan_id, item_key, checked, updated_at) "
            + "VALUES (#{planId}, #{itemKey}, #{checked}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ShoppingCheck check);

    @Update("UPDATE shopping_check SET checked = #{checked}, updated_at = #{updatedAt} WHERE id = #{id}")
    int update(ShoppingCheck check);

    @Delete("DELETE FROM shopping_check WHERE plan_id = #{planId}")
    int deleteByPlanId(@Param("planId") Long planId);
}
