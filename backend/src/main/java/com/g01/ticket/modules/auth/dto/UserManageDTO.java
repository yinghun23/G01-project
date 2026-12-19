package com.g01.ticket.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 调度员管理账号的通用请求体，未填写的字段保持原值。 */
@Data
@Schema(description = "账号管理请求")
public class UserManageDTO {

    @Schema(description = "状态：1 启用，0 禁用（待审核账号请走审核接口）")
    private Integer status;

    @Schema(description = "角色：REPORTER / ENGINEER / DISPATCHER")
    @Pattern(regexp = "REPORTER|ENGINEER|DISPATCHER", message = "角色只能是 REPORTER / ENGINEER / DISPATCHER")
    private String roleCode;

    @Schema(description = "重置后的新密码，留空表示不重置", example = "Test@1234")
    @Size(min = 8, max = 32, message = "密码长度需在 8-32 之间")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码必须同时包含字母和数字")
    private String newPassword;

    @Schema(description = "操作备注，写入留痕")
    @Size(max = 200, message = "备注不能超过 200 个字符")
    private String reason;
}
