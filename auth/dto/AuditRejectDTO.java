package com.g01.ticket.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "审核拒绝请求")
public class AuditRejectDTO {

    @Schema(description = "拒绝原因", example = "信息不完整，请补充后重新注册")
    @Size(max = 255, message = "拒绝原因不能超过 255 个字符")
    private String reason;
}
