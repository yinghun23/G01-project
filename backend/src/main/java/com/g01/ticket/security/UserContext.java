package com.g01.ticket.security;

import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;

/**
 * 当前登录用户上下文。
 * <p>由 {@link JwtInterceptor} 在 preHandle 写入、afterCompletion 清除，避免线程复用导致串号。</p>
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static LoginUser getRequired() {
        LoginUser loginUser = HOLDER.get();
        if (loginUser == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return loginUser;
    }

    public static Long getUserId() {
        return getRequired().getUserId();
    }

    public static RoleCode getRole() {
        return getRequired().getRole();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
