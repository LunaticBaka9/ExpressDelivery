package com.lunaticbaka.backend.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口角色鉴权注解
 *
 * <p>用法：
 * - @RequireRoles -> 仅要求已登录，不限角色；
 * - @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT}) -> 仅允许指定角色访问。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRoles {
    String[] value() default {};
}
