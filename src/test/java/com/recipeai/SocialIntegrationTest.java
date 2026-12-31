package com.recipeai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 覆盖社区互动（点赞 / 评论 / 关注 / 动态 / 个人主页）。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SocialIntegrationTest {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode perform(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(builder).andExpect(status().is(expectedStatus)).andReturn();
        String text = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return text.isBlank() ? objectMapper.nullNode() : objectMapper.readTree(text);
    }

    private MockHttpServletRequestBuilder postJson(String url, Object body, String token) throws Exception {
        MockHttpServletRequestBuilder builder = post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    private JsonNode registerUser() throws Exception {
        int n = COUNTER.incrementAndGet();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "soc" + n + Long.toString(System.nanoTime(), 36));
        body.put("password", "secret123");
        body.put("nickname", "社区测试用户" + n);
        return perform(postJson("/api/auth/register", body, null), 200).path("data");
    }

    private Map<String, Object> recipeBody(String title) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("summary", "社区互动测试用菜谱。");
        body.put("cuisine", "家常菜");
        body.put("difficulty", "简单");
        body.put("prepMinutes", 5);
        body.put("cookMinutes", 10);
        body.put("servings", 2);
        body.put("caloriesPerServing", 260);
        body.put("tags", List.of("测试"));
        body.put("tips", List.of("测试小贴士。"));
        body.put("ingredients", List.of(
                Map.of("name", "北豆腐", "amount", 300, "unit", "g", "note", ""),
                Map.of("name", "生抽", "amount", 10, "unit", "ml", "note", "")));
        body.put("steps", List.of(
                Map.of("action", "北豆腐切块焯水。", "durationMinutes", 3),
                Map.of("action", "加生抽小火烧入味。", "durationMinutes", 5)));
        return body;
    }

    /* ------------------------------------------------------------------ */

    @Test
    void likeAndCommentFlowRespectsPermissions() throws Exception {
        JsonNode author = registerUser();
        String authorToken = author.path("token").asText();
        JsonNode reader = registerUser();
        String readerToken = reader.path("token").asText();
        long recipeId = perform(postJson("/api/recipes", recipeBody("社区互动测试豆腐"), authorToken), 200)
                .path("data").path("id").asLong();

        // 点赞 / 取消点赞，详情里的计数与状态同步
        JsonNode liked = perform(auth(post("/api/recipes/" + recipeId + "/like"), readerToken), 200).path("data");
        assertThat(liked.path("liked").asBoolean()).isTrue();
        assertThat(liked.path("likeCount").asInt()).isEqualTo(1);
        JsonNode detail = perform(auth(get("/api/recipes/" + recipeId), readerToken), 200).path("data");
        assertThat(detail.path("liked").asBoolean()).isTrue();
        assertThat(detail.path("likeCount").asInt()).isEqualTo(1);
        JsonNode unliked = perform(auth(post("/api/recipes/" + recipeId + "/like"), readerToken), 200).path("data");
        assertThat(unliked.path("liked").asBoolean()).isFalse();
        assertThat(unliked.path("likeCount").asInt()).isZero();

        // 评论：新增、列表、越权删除 403、作者删除成功
        JsonNode comment = perform(postJson("/api/recipes/" + recipeId + "/comments",
                Map.of("content", "看起来很好吃，周末试试！"), readerToken), 200).path("data");
        long commentId = comment.path("id").asLong();
        assertThat(commentId).isPositive();
        assertThat(comment.path("nickname").asText()).startsWith("社区测试用户");
        assertThat(comment.path("canDelete").asBoolean()).isTrue();

        JsonNode list = perform(auth(get("/api/recipes/" + recipeId + "/comments"), authorToken), 200).path("data");
        assertThat(list).hasSize(1);
        assertThat(list.get(0).path("content").asText()).contains("周末试试");
        assertThat(list.get(0).path("canDelete").asBoolean()).isFalse();

        // 另一名读者不能删除别人的评论
        JsonNode third = registerUser();
        perform(auth(delete("/api/comments/" + commentId), third.path("token").asText()), 403);
        // 评论作者自己可以删除
        perform(auth(delete("/api/comments/" + commentId), readerToken), 200);
        JsonNode after = perform(auth(get("/api/recipes/" + recipeId + "/comments"), authorToken), 200).path("data");
        assertThat(after).isEmpty();

        // 空评论 400
        perform(postJson("/api/recipes/" + recipeId + "/comments", Map.of("content", "   "), readerToken), 400);

        // 删除菜谱时一并清理点赞与评论（不报错且详情 404）
        perform(auth(post("/api/recipes/" + recipeId + "/like"), readerToken), 200);
        perform(postJson("/api/recipes/" + recipeId + "/comments", Map.of("content", "清理测试"), readerToken), 200);
        perform(auth(delete("/api/recipes/" + recipeId), authorToken), 200);
        perform(auth(get("/api/recipes/" + recipeId), readerToken), 404);
    }

    @Test
    void followProfileAndCommunityFeedWork() throws Exception {
        JsonNode author = registerUser();
        String authorToken = author.path("token").asText();
        long authorId = author.path("user").path("id").asLong();
        JsonNode reader = registerUser();
        String readerToken = reader.path("token").asText();

        long recipeId = perform(postJson("/api/recipes", recipeBody("关注动态测试菜"), authorToken), 200)
                .path("data").path("id").asLong();

        // 不能关注自己
        perform(auth(post("/api/users/" + authorId + "/follow"), authorToken), 400);

        // 关注前：关注动态为空，个人主页显示未关注
        JsonNode beforeFeed = perform(auth(get("/api/community/feed").param("following", "true"), readerToken), 200)
                .path("data");
        assertThat(beforeFeed.path("total").asLong()).isZero();
        JsonNode beforeProfile = perform(auth(get("/api/users/" + authorId + "/profile"), readerToken), 200).path("data");
        assertThat(beforeProfile.path("following").asBoolean()).isFalse();
        assertThat(beforeProfile.path("followerCount").asInt()).isZero();
        assertThat(beforeProfile.path("self").asBoolean()).isFalse();

        // 关注后：粉丝数 +1，关注动态出现该菜谱，个人主页展示菜谱
        JsonNode followed = perform(auth(post("/api/users/" + authorId + "/follow"), readerToken), 200).path("data");
        assertThat(followed.path("following").asBoolean()).isTrue();
        assertThat(followed.path("followerCount").asInt()).isEqualTo(1);

        JsonNode feed = perform(auth(get("/api/community/feed").param("following", "true"), readerToken), 200).path("data");
        assertThat(feed.path("total").asLong()).isGreaterThanOrEqualTo(1);
        boolean found = false;
        for (JsonNode item : feed.path("items")) {
            if (item.path("id").asLong() == recipeId) {
                found = true;
                assertThat(item.path("ownerName").asText()).startsWith("社区测试用户");
                assertThat(item.path("likeCount").isNumber()).isTrue();
                assertThat(item.path("commentCount").isNumber()).isTrue();
            }
        }
        assertThat(found).isTrue();

        JsonNode profile = perform(auth(get("/api/users/" + authorId + "/profile"), readerToken), 200).path("data");
        assertThat(profile.path("following").asBoolean()).isTrue();
        assertThat(profile.path("followerCount").asInt()).isEqualTo(1);
        assertThat(profile.path("recipeCount").asInt()).isEqualTo(1);
        assertThat(profile.path("recipes")).hasSize(1);
        assertThat(profile.path("recipes").get(0).path("title").asText()).isEqualTo("关注动态测试菜");

        // 作者的自己主页标记 self
        JsonNode selfProfile = perform(auth(get("/api/users/" + authorId + "/profile"), authorToken), 200).path("data");
        assertThat(selfProfile.path("self").asBoolean()).isTrue();

        // 取消关注
        JsonNode unfollowed = perform(auth(post("/api/users/" + authorId + "/follow"), readerToken), 200).path("data");
        assertThat(unfollowed.path("following").asBoolean()).isFalse();
        assertThat(unfollowed.path("followerCount").asInt()).isZero();

        // 全部动态包含该菜谱
        JsonNode allFeed = perform(auth(get("/api/community/feed").param("size", "50"), readerToken), 200).path("data");
        assertThat(allFeed.path("total").asLong()).isGreaterThanOrEqualTo(1);
    }
}
