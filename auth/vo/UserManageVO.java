package com.g01.ticket.modules.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "账号管理列表项（不含密码）")
public class UserManageVO {

    private Long id;
    private String username;
    private String realName;
    private String phone;
    private String dept;
    private String roleCode;
    private String roleLabel;
    private Integer status;
    private String statusLabel;
    @Schema(description = "是否有工程师档案")
    private Boolean hasEngineerProfile;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
