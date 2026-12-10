package com.g01.ticket.modules.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "登录响应")
public class LoginVO {

    @Schema(description = "JWT 令牌")
    private String token;

    @Schema(description = "令牌类型，固定 Bearer")
    private String tokenType;

    @Schema(description = "有效期（秒）")
    private long expiresIn;

    @Schema(description = "用户信息")
    private UserInfoVO user;
}
