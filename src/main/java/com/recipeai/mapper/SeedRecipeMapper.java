package com.recipeai.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 示例菜谱种子台账：按标题记录已经处理过的内置示例，用于旧库增量补种。 */
@Mapper
public interface SeedRecipeMapper {

    @Select("SELECT seed_title FROM seed_recipe")
    List<String> findSeedTitles();

    @Insert("INSERT INTO seed_recipe (seed_title, recipe_id, seeded_at) "
            + "VALUES (#{title}, #{recipeId}, CURRENT_TIMESTAMP)")
    int insert(@Param("title") String title, @Param("recipeId") Long recipeId);
}
