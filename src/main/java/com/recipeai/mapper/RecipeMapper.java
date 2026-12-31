package com.recipeai.mapper;

import com.recipeai.domain.Recipe;
import com.recipeai.dto.stats.NameCount;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface RecipeMapper {

    /** 菜谱卡片/详情通用查询列：作者昵称、当前用户是否收藏/点赞、点赞数与评论数。 */
    String CARD_COLUMNS = "r.*, u.nickname AS owner_name, "
            + "CASE WHEN EXISTS (SELECT 1 FROM favorite f WHERE f.recipe_id = r.id AND f.user_id = #{userId}) "
            + "THEN TRUE ELSE FALSE END AS favorited, "
            + "CASE WHEN EXISTS (SELECT 1 FROM recipe_like rl WHERE rl.recipe_id = r.id AND rl.user_id = #{userId}) "
            + "THEN TRUE ELSE FALSE END AS liked, "
            + "(SELECT COUNT(*) FROM recipe_like rl2 WHERE rl2.recipe_id = r.id) AS like_count, "
            + "(SELECT COUNT(*) FROM recipe_comment rc WHERE rc.recipe_id = r.id) AS comment_count ";

    @Insert("INSERT INTO recipe (title, summary, cuisine, difficulty, prep_minutes, cook_minutes, servings, "
            + "calories_per_serving, protein_per_serving, fat_per_serving, carbs_per_serving, tags, tips, source, "
            + "ai_model, owner_id, favorite_count, view_count, status, created_at, updated_at) VALUES "
            + "(#{title}, #{summary}, #{cuisine}, #{difficulty}, #{prepMinutes}, #{cookMinutes}, #{servings}, "
            + "#{caloriesPerServing}, #{proteinPerServing}, #{fatPerServing}, #{carbsPerServing}, #{tags}, #{tips}, "
            + "#{source}, #{aiModel}, #{ownerId}, #{favoriteCount}, #{viewCount}, #{status}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Recipe recipe);

    @Select("SELECT * FROM recipe WHERE id = #{id}")
    Recipe findById(@Param("id") Long id);

    @Select("SELECT " + CARD_COLUMNS + "FROM recipe r JOIN sys_user u ON u.id = r.owner_id "
            + "WHERE r.id = #{id} AND r.status = 'PUBLISHED'")
    Recipe findView(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE recipe SET title = #{title}, summary = #{summary}, cuisine = #{cuisine}, "
            + "difficulty = #{difficulty}, prep_minutes = #{prepMinutes}, cook_minutes = #{cookMinutes}, "
            + "servings = #{servings}, calories_per_serving = #{caloriesPerServing}, "
            + "protein_per_serving = #{proteinPerServing}, fat_per_serving = #{fatPerServing}, "
            + "carbs_per_serving = #{carbsPerServing}, tags = #{tags}, tips = #{tips}, updated_at = #{updatedAt} "
            + "WHERE id = #{id}")
    int update(Recipe recipe);

    @Delete("DELETE FROM recipe WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    @Update("UPDATE recipe SET view_count = view_count + 1 WHERE id = #{id}")
    int incrementView(@Param("id") Long id);

    @Update("UPDATE recipe SET favorite_count = #{count} WHERE id = #{id}")
    int updateFavoriteCount(@Param("id") Long id, @Param("count") int count);

    @Select("<script>"
            + "SELECT " + CARD_COLUMNS
            + "FROM recipe r JOIN sys_user u ON u.id = r.owner_id "
            + "<where> r.status = 'PUBLISHED' "
            + "<if test='keyword != null and keyword != \"\"'>"
            + " AND (r.title LIKE CONCAT('%', #{keyword}, '%') OR r.summary LIKE CONCAT('%', #{keyword}, '%') "
            + " OR r.tags LIKE CONCAT('%', #{keyword}, '%'))"
            + "</if>"
            + "<if test='cuisine != null and cuisine != \"\"'> AND r.cuisine = #{cuisine}</if>"
            + "<if test='difficulty != null and difficulty != \"\"'> AND r.difficulty = #{difficulty}</if>"
            + "<if test='tag != null and tag != \"\"'> AND r.tags LIKE CONCAT('%', #{tag}, '%')</if>"
            + "<if test='favoriteOnly'> AND EXISTS (SELECT 1 FROM favorite ff WHERE ff.recipe_id = r.id "
            + "AND ff.user_id = #{userId})</if>"
            + "<if test='mine'> AND r.owner_id = #{userId}</if>"
            + "</where> ORDER BY ${orderBy} LIMIT #{limit} OFFSET #{offset}"
            + "</script>")
    List<Recipe> search(@Param("userId") Long userId,
                        @Param("keyword") String keyword,
                        @Param("cuisine") String cuisine,
                        @Param("difficulty") String difficulty,
                        @Param("tag") String tag,
                        @Param("favoriteOnly") boolean favoriteOnly,
                        @Param("mine") boolean mine,
                        @Param("orderBy") String orderBy,
                        @Param("limit") int limit,
                        @Param("offset") int offset);

    @Select("<script>"
            + "SELECT COUNT(*) FROM recipe r "
            + "<where> r.status = 'PUBLISHED' "
            + "<if test='keyword != null and keyword != \"\"'>"
            + " AND (r.title LIKE CONCAT('%', #{keyword}, '%') OR r.summary LIKE CONCAT('%', #{keyword}, '%') "
            + " OR r.tags LIKE CONCAT('%', #{keyword}, '%'))"
            + "</if>"
            + "<if test='cuisine != null and cuisine != \"\"'> AND r.cuisine = #{cuisine}</if>"
            + "<if test='difficulty != null and difficulty != \"\"'> AND r.difficulty = #{difficulty}</if>"
            + "<if test='tag != null and tag != \"\"'> AND r.tags LIKE CONCAT('%', #{tag}, '%')</if>"
            + "<if test='favoriteOnly'> AND EXISTS (SELECT 1 FROM favorite ff WHERE ff.recipe_id = r.id "
            + "AND ff.user_id = #{userId})</if>"
            + "<if test='mine'> AND r.owner_id = #{userId}</if>"
            + "</where>"
            + "</script>")
    long countSearch(@Param("userId") Long userId,
                     @Param("keyword") String keyword,
                     @Param("cuisine") String cuisine,
                     @Param("difficulty") String difficulty,
                     @Param("tag") String tag,
                     @Param("favoriteOnly") boolean favoriteOnly,
                     @Param("mine") boolean mine);

    @Select("SELECT COUNT(*) FROM recipe WHERE status = 'PUBLISHED'")
    long countPublished();

    @Select("SELECT title FROM recipe WHERE status = 'PUBLISHED'")
    List<String> findPublishedTitles();

    @Select("SELECT COUNT(*) FROM recipe WHERE status = 'PUBLISHED' AND owner_id = #{userId}")
    long countPublishedByOwner(@Param("userId") Long userId);

    @Select("SELECT cuisine AS name, COUNT(*) AS count FROM recipe "
            + "WHERE status = 'PUBLISHED' AND cuisine IS NOT NULL AND cuisine <> '' "
            + "GROUP BY cuisine ORDER BY COUNT(*) DESC LIMIT #{limit}")
    List<NameCount> countByCuisine(@Param("limit") int limit);

    /** 社区动态：全部已发布菜谱，或仅我关注的人发布的菜谱。 */
    @Select("<script>"
            + "SELECT " + CARD_COLUMNS
            + "FROM recipe r JOIN sys_user u ON u.id = r.owner_id "
            + "WHERE r.status = 'PUBLISHED' "
            + "<if test='followingOnly'> AND EXISTS (SELECT 1 FROM user_follow uf "
            + "WHERE uf.followee_id = r.owner_id AND uf.follower_id = #{userId})</if> "
            + "ORDER BY r.id DESC LIMIT #{limit} OFFSET #{offset}"
            + "</script>")
    List<Recipe> findFeed(@Param("userId") Long userId,
                          @Param("followingOnly") boolean followingOnly,
                          @Param("limit") int limit,
                          @Param("offset") int offset);

    @Select("<script>"
            + "SELECT COUNT(*) FROM recipe r WHERE r.status = 'PUBLISHED' "
            + "<if test='followingOnly'> AND EXISTS (SELECT 1 FROM user_follow uf "
            + "WHERE uf.followee_id = r.owner_id AND uf.follower_id = #{userId})</if>"
            + "</script>")
    long countFeed(@Param("userId") Long userId, @Param("followingOnly") boolean followingOnly);

    /** 某个用户发布的全部菜谱（用于个人主页）。 */
    @Select("SELECT " + CARD_COLUMNS + "FROM recipe r JOIN sys_user u ON u.id = r.owner_id "
            + "WHERE r.owner_id = #{ownerId} AND r.status = 'PUBLISHED' ORDER BY r.id DESC LIMIT #{limit}")
    List<Recipe> findByOwner(@Param("ownerId") Long ownerId, @Param("userId") Long userId,
                             @Param("limit") int limit);
}
