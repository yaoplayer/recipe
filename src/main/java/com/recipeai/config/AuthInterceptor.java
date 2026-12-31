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
        // 游客模式：未登录时放行菜谱库的只读浏览（列表 / 详情 / 相似推荐）。
        if ((header == null || !header.startsWith(BEARER_PREFIX)) && isVisitorReadAllowed(request)) {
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

    /** 游客可浏览的只读接口：菜谱列表、菜谱详情与相似推荐。 */
    private boolean isVisitorReadAllowed(HttpServletRequest request) {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        String uri = request.getRequestURI();
        return uri.equals("/api/recipes") || uri.matches("/api/recipes/\\d+")
                || uri.matches("/api/recipes/\\d+/similar")
                || uri.matches("/api/recipes/\\d+/comments");
    }

    private boolean reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(status, message));
        return false;
    }
}
