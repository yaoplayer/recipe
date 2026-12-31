package com.recipeai.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipeai.common.ApiResponse;
import com.recipeai.common.TokenUtils;
import com.recipeai.common.UserContext;
import com.recipeai.domain.User;
import com.recipeai.mapper.UserMapper;
import com.recipeai.service.SessionStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final SessionStore sessionStore;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        // 游客模式：放行只读浏览与无需账号的体验功能。
        if ((header == null || !header.startsWith(BEARER_PREFIX)) && isVisitorAllowed(request)) {
            return true;
        }
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return reject(response, 401, "请先登录后再操作");
        }
        String rawToken = header.substring(BEARER_PREFIX.length()).trim();
        if (rawToken.isEmpty()) {
            return reject(response, 401, "请先登录后再操作");
        }
        String tokenHash = TokenUtils.sha256Hex(rawToken);
        // 先查 Redis 会话缓存，未命中再回源 user_token 表；Redis 不可用时自动走数据库。
        SessionStore.SessionInfo session = sessionStore.resolve(tokenHash);
        if (session == null) {
            return reject(response, 401, "登录状态已失效，请重新登录");
        }
        if (session.expiresAt().isBefore(LocalDateTime.now())) {
            sessionStore.delete(tokenHash);
            return reject(response, 401, "登录已过期，请重新登录");
        }
        User user = userMapper.findById(session.userId());
        if (user == null) {
            return reject(response, 401, "账号不存在，请重新登录");
        }
        UserContext.set(new UserContext.Session(user, tokenHash));
        if (request.getRequestURI().startsWith("/api/admin") && !"ADMIN".equals(user.getRole())) {
            UserContext.clear();
            return reject(response, 403, "仅管理员可以访问该功能");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        UserContext.clear();
    }

    /** 游客可访问的接口：只读浏览 + 无需账号的体验功能（生成走预览模式，不落库）。 */
    private boolean isVisitorAllowed(HttpServletRequest request) {
        String method = request.getMethod();
        String uri = request.getRequestURI();
        if ("GET".equalsIgnoreCase(method)) {
            // 只读浏览：菜谱列表 / 详情 / 相似推荐 / 评论，社区动态，用户主页
            return uri.equals("/api/recipes") || uri.matches("/api/recipes/\\d+")
                    || uri.matches("/api/recipes/\\d+/similar")
                    || uri.matches("/api/recipes/\\d+/comments")
                    || uri.equals("/api/community/feed")
                    || uri.matches("/api/users/\\d+/profile")
                    || uri.equals("/api/i18n/content");
        }
        if ("POST".equalsIgnoreCase(method)) {
            // 体验功能：AI 生成菜谱（游客预览，不保存），冰箱食材匹配（本地查询）
            return uri.equals("/api/generations")
                    || uri.equals("/api/recommendations/by-ingredients");
        }
        return false;
    }

    private boolean reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(status, message));
        return false;
    }
}
