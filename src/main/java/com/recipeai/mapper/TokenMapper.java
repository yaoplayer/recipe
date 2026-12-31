package com.recipeai.mapper;

import com.recipeai.domain.UserToken;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface TokenMapper {

    @Insert("INSERT INTO user_token (token, user_id, expires_at, created_at) "
            + "VALUES (#{token}, #{userId}, #{expiresAt}, #{createdAt})")
    int insert(UserToken token);

    @Select("SELECT * FROM user_token WHERE token = #{token}")
    UserToken findByToken(@Param("token") String token);

    @Delete("DELETE FROM user_token WHERE token = #{token}")
    int deleteByToken(@Param("token") String token);

    @Delete("DELETE FROM user_token WHERE expires_at < #{now}")
    int deleteExpired(@Param("now") LocalDateTime now);
}
