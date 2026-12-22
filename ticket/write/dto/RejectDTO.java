package com.g01.ticket.modules.ticket.write.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 需要原因的写操作（驳回建议/返工/强关）。 */
@Data
public class RejectDTO {
    @NotBlank(message = "requestId 不能为空（幂等必需）")
    private String requestId;

    @NotBlank(message = "原因不能为空")
    @Size(max = 255, message = "原因长度不能超过255")
    private String reason;
}
