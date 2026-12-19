package com.g01.ticket.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "注册请求")
public class RegisterDTO {

    @Schema(description = "用户名", example = "reporter09")
    @NotBlank(message = "用户名不能为空")
    @Size(min = 4, max = 50, message = "用户名长度需在 4-50 之间")
    @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_]{3,49}$", message = "用户名需以字母开头，只能包含字母、数字、下划线")
    private String username;

    @Schema(description = "密码，至少 8 位且包含字母和数字", example = "Test@1234")
    @NotBlank(message = "密码不能为空")
    @Size(min = 8, max = 32, message = "密码长度需在 8-32 之间")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码必须同时包含字母和数字")
    private String password;

    @Schema(description = "姓名", example = "张三")
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String realName;

    @Schema(description = "手机号（模拟数据）", example = "13800000001")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Schema(description = "注册角色：REPORTER 提交人（直接启用）/ ENGINEER 工程师（待调度员审核）", example = "ENGINEER")
    @Pattern(regexp = "REPORTER|ENGINEER", message = "注册角色只能是 REPORTER 或 ENGINEER")
    private String roleCode;

    @Schema(description = "部门/院系", example = "计算机学院")
    @Size(max = 50, message = "部门不能超过 50 个字符")
    private String dept;
}
