package com.lunaticbaka.backend.auth;

import java.time.LocalDateTime;

/**
 * 当前已登录会话快照
 */
public record AuthSession(
        String token,
        Long userId,
        String username,
        String role,
        LocalDateTime expireAt
) {
    public boolean isExpired() {
        return expireAt != null && LocalDateTime.now().isAfter(expireAt);
    }
}
