package com.recipeai.service;

import com.recipeai.common.BusinessException;
import com.recipeai.common.PasswordHasher;
import com.recipeai.common.TokenUtils;
import com.recipeai.common.UserContext;
import com.recipeai.config.AuthProperties;
import com.recipeai.domain.User;
import com.recipeai.domain.UserToken;
import com.recipeai.dto.auth.AuthResponse;
import com.recipeai.dto.auth.LoginRequest;
import com.recipeai.dto.auth.RegisterRequest;
import com.recipeai.dto.auth.UserView;
import com.recipeai.mapper.TokenMapper;
import com.recipeai.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final TokenMapper tokenMapper;
    private final AuthProperties authProperties;
    private final SessionStore sessionStore;
    private final CacheService cacheService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.username().trim();
        if (userMapper.findByUsername(username) != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "用户名已被占用，换一个试试");
        }
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(PasswordHasher.hash(request.password()));
        user.setNickname(request.nickname().trim());
        user.setRole("USER");
        user.setCreatedAt(LocalDateTime.now());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(HttpStatus.CONFLICT, "用户名已被占用，换一个试试");
        }
        cacheService.bumpVersion("stats:ver");
        String token = issueToken(user.getId());
        return new AuthResponse(token, UserView.from(user));
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userMapper.findByUsername(request.username().trim());
        if (user == null || !PasswordHasher.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        String token = issueToken(user.getId());
        return new AuthResponse(token, UserView.from(user));
    }

    public void logout() {
        UserContext.Session session = UserContext.getSession();
        if (session != null && session.tokenHash() != null) {
            sessionStore.delete(session.tokenHash());
        }
    }

    public UserView me() {
        return UserView.from(UserContext.currentUser());
    }

    private String issueToken(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        tokenMapper.deleteExpired(now);
        String raw = TokenUtils.randomToken();
        String tokenHash = TokenUtils.sha256Hex(raw);
        UserToken token = new UserToken();
        token.setToken(tokenHash);
        token.setUserId(userId);
        token.setExpiresAt(now.plusDays(Math.max(1, authProperties.getTokenTtlDays())));
        token.setCreatedAt(now);
        tokenMapper.insert(token);
        // 会话写入 Redis（TTL 与 token 有效期一致）；MySQL 仍是持久化来源，Redis 丢失时可回源。
        sessionStore.cacheSession(tokenHash, userId, token.getExpiresAt());
        return raw;
    }
}
