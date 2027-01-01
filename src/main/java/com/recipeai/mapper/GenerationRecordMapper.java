package com.recipeai.mapper;

import com.recipeai.domain.GenerationRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface GenerationRecordMapper {

    @Insert("INSERT INTO generation_record (user_id, request_json, status, recipe_id, provider, model, "
            + "prompt_version, attempts, latency_ms, prompt_tokens, completion_tokens, error_message, raw_excerpt, "
            + "created_at) VALUES (#{userId}, #{requestJson}, #{status}, #{recipeId}, #{provider}, #{model}, "
            + "#{promptVersion}, #{attempts}, #{latencyMs}, #{promptTokens}, #{completionTokens}, #{errorMessage}, "
            + "#{rawExcerpt}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(GenerationRecord record);

    @Select("SELECT g.*, r.title AS recipe_title FROM generation_record g "
            + "LEFT JOIN recipe r ON r.id = g.recipe_id WHERE g.user_id = #{userId} "
            + "ORDER BY g.id DESC LIMIT #{limit} OFFSET #{offset}")
    List<GenerationRecord> findByUser(@Param("userId") Long userId,
                                      @Param("limit") int limit,
                                      @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM generation_record WHERE user_id = #{userId}")
    long countByUser(@Param("userId") Long userId);

    @Select("SELECT DISTINCT recipe_id FROM generation_record WHERE user_id = #{userId} AND status = 'SUCCESS' "
            + "AND recipe_id IS NOT NULL AND created_at >= #{weekStart} ORDER BY recipe_id DESC")
    java.util.List<Long> selectWeeklyRecipeIds(@Param("userId") Long userId, @Param("weekStart") Object weekStart);

    @Select("SELECT COUNT(*) FROM generation_record WHERE user_id = #{userId} AND status = #{status}")
    long countByUserAndStatus(@Param("userId") Long userId, @Param("status") String status);

    @Select("SELECT COALESCE(AVG(latency_ms), 0) FROM generation_record WHERE user_id = #{userId}")
    double avgLatencyByUser(@Param("userId") Long userId);

    @Select("SELECT g.*, r.title AS recipe_title FROM generation_record g "
            + "LEFT JOIN recipe r ON r.id = g.recipe_id WHERE g.user_id = #{userId} AND g.created_at >= #{since} "
            + "ORDER BY g.id ASC")
    List<GenerationRecord> findByUserSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Update("UPDATE generation_record SET recipe_id = NULL WHERE recipe_id = #{recipeId}")
    int clearRecipeReference(@Param("recipeId") Long recipeId);

    /** 全部生成请求 JSON（用于把记录里的 idea 想法纳入动态翻译词典）。 */
    @Select("SELECT request_json FROM generation_record WHERE request_json IS NOT NULL AND request_json <> ''")
    List<String> selectRequestJsons();
}
