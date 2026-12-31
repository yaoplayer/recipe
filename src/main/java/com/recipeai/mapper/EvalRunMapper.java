package com.recipeai.mapper;

import com.recipeai.domain.EvalRun;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface EvalRunMapper {

    @Insert("INSERT INTO eval_run (provider, model, result_json, created_at) "
            + "VALUES (#{provider}, #{model}, #{resultJson}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EvalRun run);

    @Select("SELECT * FROM eval_run WHERE provider = #{provider} ORDER BY id DESC LIMIT 1")
    EvalRun findLatestByProvider(@Param("provider") String provider);

    @Select("SELECT * FROM eval_run ORDER BY id ASC LIMIT 50")
    java.util.List<EvalRun> selectRecent();
}
