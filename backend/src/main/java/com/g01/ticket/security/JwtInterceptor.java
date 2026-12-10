package com.g01.ticket.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * JWT 拦截器：
 * 1. 校验 Token 并把登录用户放进 {@link UserContext}；
 * 2. 读取 {@link RequireRole}，做垂直权限校验。
 * <p>在拦截器里抛异常不会被 @RestControllerAdvice 捕获，所以这里直接写响应。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final com.g01.ticket.config.JwtProperties jwtProperties;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        String header = request.getHeader(jwtProperties.getHeader());
        if (header == null || header.isBlank()) {
            writeJson(response, 401, "未登录或登录已过期");
            return false;
        }

        String token = header.startsWith(jwtProperties.getPrefix())
                ? header.substring(jwtProperties.getPrefix().length())
                : header;

        LoginUser loginUser;
        try {
            loginUser = jwtUtil.parse(token.trim());
        } catch (RuntimeException e) {
            writeJson(response, 401, "登录凭证无效或已过期");
            return false;
        }
        UserContext.set(loginUser);

        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole != null && !hasAnyRole(loginUser.getRole(), requireRole.value())) {
            UserContext.clear();
            log.warn("越权访问 uri={} user={} role={}", request.getRequestURI(),
                    loginUser.getUsername(), loginUser.getRole());
            writeJson(response, 403, "当前角色无权执行该操作");
            return false;
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    private boolean hasAnyRole(RoleCode current, RoleCode[] allowed) {
        if (current == null) {
            return false;
        }
        for (RoleCode role : allowed) {
            if (role == current) {
                return true;
            }
        }
        return false;
    }

    private void writeJson(HttpServletResponse response, int code, String message) throws Exception {
        response.setStatus(code);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(
                com.g01.ticket.common.result.Result.fail(code, message)));
    }
}
