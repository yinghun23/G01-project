package com.g01.ticket.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
@Schema(description = "账号列表查询")
public class UserQueryDTO {

    @Schema(description = "用户名/姓名关键词")
    private String keyword;

    @Schema(description = "状态：1 启用，0 禁用，2 待审核")
    private Integer status;

    @Schema(description = "角色：REPORTER / ENGINEER / DISPATCHER")
    private String roleCode;

    @Min(value = 1, message = "pageNum 最小为 1")
    private long pageNum = 1;

    @Min(value = 1, message = "pageSize 最小为 1")
    @Max(value = 200, message = "pageSize 最大为 200")
    private long pageSize = 20;
}
