package com.g01.ticket.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置，全部来自环境变量，仓库内不出现真实密钥。
 */
@Data
@Component
@ConfigurationProperties(prefix = "g01.jwt")
public class JwtProperties {

    /** 签名密钥，HS256 要求至少 32 字节 */
    private String secret;

    /** 有效期，单位毫秒 */
    private long expire = 7200000L;

    /** 请求头名称 */
    private String header = "Authorization";

    /** 令牌前缀 */
    private String prefix = "Bearer ";
}
