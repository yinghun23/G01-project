package com.g01.ticket.modules.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "当前登录用户信息")
public class UserInfoVO {

    @Schema(description = "用户 id")
    private Long id;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "姓名")
    private String realName;

    @Schema(description = "角色编码：REPORTER / ENGINEER / DISPATCHER")
    private String role;

    @Schema(description = "角色名称")
    private String roleLabel;

    @Schema(description = "部门")
    private String dept;
}
