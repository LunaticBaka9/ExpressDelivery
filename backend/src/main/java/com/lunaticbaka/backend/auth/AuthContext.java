package com.lunaticbaka.backend.auth;

/**
 * 基于 ThreadLocal 的请求级登录上下文，拦截器在请求结束时必须调用 clear() 防止内存泄漏
 */
public final class AuthContext {

    private static final ThreadLocal<AuthSession> CURRENT = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(AuthSession session) {
        CURRENT.set(session);
    }

    public static AuthSession get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
