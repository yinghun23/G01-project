package com.g01.ticket.modules.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** 调度员审核列表里的待审核账号，绝不包含密码字段。 */
@Data
@Builder
@Schema(description = "待审核账号")
public class PendingUserVO {

    private Long id;
    private String username;
    private String realName;
    private String phone;
    private String dept;
    private String roleCode;
    private String roleLabel;

    @Schema(description = "状态：2 待审核")
    private Integer status;

    @Schema(description = "状态名称：待审核")
    private String statusLabel;

    private LocalDateTime createTime;
}
