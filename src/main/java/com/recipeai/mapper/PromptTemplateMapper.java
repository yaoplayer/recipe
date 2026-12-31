package com.recipeai.mapper;

import com.recipeai.domain.PromptTemplate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PromptTemplateMapper {

    @Select("SELECT * FROM prompt_template WHERE is_active = 1 ORDER BY id DESC LIMIT 1")
    PromptTemplate findActive();

    @Select("SELECT * FROM prompt_template WHERE id = #{id}")
    PromptTemplate findById(@Param("id") Long id);

    @Select("SELECT COUNT(*) FROM prompt_template")
    long countAll();

    @Insert("INSERT INTO prompt_template (name, system_prompt, user_prompt_template, temperature, max_tokens, "
            + "is_active, version, created_at, updated_at) VALUES (#{name}, #{systemPrompt}, #{userPromptTemplate}, "
            + "#{temperature}, #{maxTokens}, #{isActive}, #{version}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(PromptTemplate template);

    @Update("UPDATE prompt_template SET name = #{name}, system_prompt = #{systemPrompt}, "
            + "user_prompt_template = #{userPromptTemplate}, temperature = #{temperature}, "
            + "max_tokens = #{maxTokens}, is_active = 1, version = #{version}, updated_at = #{updatedAt} "
            + "WHERE id = #{id}")
    int update(PromptTemplate template);
}
