package com.g01.ticket.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 角色限制注解，标在 Controller 类或方法上。
 * <p>由 {@link JwtInterceptor} 读取并校验；标在方法上优先于类。</p>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    RoleCode[] value();
}
