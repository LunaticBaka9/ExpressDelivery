package com.lunaticbaka.backend.auth;

import com.lunaticbaka.backend.common.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 角色鉴权拦截器：解析请求头 Token，并校验接口上的 @RequireRoles 权限声明
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final AuthTokenService authTokenService;
    private final boolean authEnabled;

    public AuthInterceptor(
            AuthTokenService authTokenService,
            @Value("${auth.enabled:true}") boolean authEnabled
    ) {
        this.authTokenService = authTokenService;
        this.authEnabled = authEnabled;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()) || !(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        String token = extractToken(request);
        AuthSession session = authTokenService.verifyToken(token);
        if (session != null) {
            AuthContext.set(session);
        }

        if (!authEnabled) {
            return true;
        }

        RequireRoles requireRoles = handlerMethod.getMethodAnnotation(RequireRoles.class);
        if (requireRoles == null) {
            requireRoles = handlerMethod.getBeanType().getAnnotation(RequireRoles.class);
        }
        if (requireRoles == null) {
            return true;
        }

        if (session == null) {
            throw new BusinessException(401, "未登录或登录状态已过期，请先登录");
        }

        String[] allowedRoles = requireRoles.value();
        if (allowedRoles.length > 0 && Arrays.stream(allowedRoles).noneMatch(r -> r.equalsIgnoreCase(session.role()))) {
            throw new BusinessException(403, "当前角色（" + session.role() + "）无权执行此操作");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }

    public static String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        String customHeader = request.getHeader("X-Auth-Token");
        return customHeader == null ? null : customHeader.trim();
    }
}
