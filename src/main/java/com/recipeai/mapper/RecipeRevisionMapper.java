package com.recipeai.mapper;

import com.recipeai.domain.RecipeRevision;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface RecipeRevisionMapper {

    @Insert("INSERT INTO recipe_revision (source_recipe_id, new_recipe_id, user_id, instruction, status, "
            + "provider, model, attempts, latency_ms, prompt_tokens, completion_tokens, error_message, created_at) "
            + "VALUES (#{sourceRecipeId}, #{newRecipeId}, #{userId}, #{instruction}, #{status}, "
            + "#{provider}, #{model}, #{attempts}, #{latencyMs}, #{promptTokens}, #{completionTokens}, "
            + "#{errorMessage}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RecipeRevision revision);

    @Select("SELECT rr.*, r.title AS source_title FROM recipe_revision rr "
            + "LEFT JOIN recipe r ON r.id = rr.source_recipe_id "
            + "WHERE rr.new_recipe_id = #{newRecipeId} AND rr.status = 'SUCCESS' "
            + "ORDER BY rr.id DESC LIMIT 1")
    RecipeRevision findOrigin(@Param("newRecipeId") Long newRecipeId);

    /** 某道菜谱作为底稿产生的所有有效改写（含产物标题），用于构建版本链。 */
    @Select("SELECT rr.*, r.title AS new_title FROM recipe_revision rr "
            + "JOIN recipe r ON r.id = rr.new_recipe_id "
            + "WHERE rr.source_recipe_id = #{sourceId} AND rr.status = 'SUCCESS' "
            + "AND rr.new_recipe_id IS NOT NULL ORDER BY rr.id ASC")
    List<RecipeRevision> findSuccessBySource(@Param("sourceId") Long sourceId);

    /** 菜谱被删除时清空“改写产物”引用：保留改写记录（操作人、指令、结果快照），但不再指向已删除的菜谱。 */
    @Update("UPDATE recipe_revision SET new_recipe_id = NULL WHERE new_recipe_id = #{recipeId}")
    int clearNewRecipeReference(@Param("recipeId") Long recipeId);

    /** 源菜谱被删除时移除以其为底稿的改写记录：source_recipe_id 为 NOT NULL 且无法再指向有效菜谱，避免来源链悬挂。 */
    @Delete("DELETE FROM recipe_revision WHERE source_recipe_id = #{recipeId}")
    int deleteBySourceRecipeId(@Param("recipeId") Long recipeId);
}
