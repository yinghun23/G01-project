package com.g01.ticket.security;

import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与解析。
 * 只做三件事：generate / parse / 启动时校验密钥长度，业务逻辑不放在这里。
 */
@Component
@RequiredArgsConstructor
public class JwtUtil {

    private final JwtProperties properties;

    private SecretKey key;

    @PostConstruct
    public void init() {
        String secret = properties.getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET 未配置或长度不足 32 字节，请通过环境变量注入");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generate(LoginUser user) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(user.getUserId()))
                .claim("username", user.getUsername())
                .claim("realName", user.getRealName())
                .claim("role", user.getRole() == null ? null : user.getRole().name())
                .claim("dept", user.getDept())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + properties.getExpire()))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public LoginUser parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return LoginUser.builder()
                    .userId(Long.valueOf(claims.getSubject()))
                    .username(claims.get("username", String.class))
                    .realName(claims.get("realName", String.class))
                    .role(RoleCode.of(claims.get("role", String.class)))
                    .dept(claims.get("dept", String.class))
                    .build();
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录凭证无效或已过期");
        }
    }
}
