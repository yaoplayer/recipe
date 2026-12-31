package com.recipeai.common;

import com.recipeai.domain.User;
import org.springframework.http.HttpStatus;

public final class UserContext {

    private static final ThreadLocal<Session> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public record Session(User user, String tokenHash) {
    }

    public static void set(Session session) {
        HOLDER.set(session);
    }

    public static Session getSession() {
        return HOLDER.get();
    }

    public static User currentUser() {
        Session session = HOLDER.get();
        if (session == null || session.user() == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        return session.user();
    }

    /** 游客（未登录）访问只读接口时返回 null。 */
    public static User currentUserOrNull() {
        Session session = HOLDER.get();
        return session == null ? null : session.user();
    }

    public static Long currentUserIdOrNull() {
        User user = currentUserOrNull();
        return user == null ? null : user.getId();
    }

    public static boolean isAdmin() {
        Session session = HOLDER.get();
        return session != null && session.user() != null && "ADMIN".equals(session.user().getRole());
    }

    public static void clear() {
        HOLDER.remove();
    }
}
