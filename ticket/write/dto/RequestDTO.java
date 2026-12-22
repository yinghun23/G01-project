package com.g01.ticket.modules.ticket.write.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 只需要 requestId 的写操作（接单/验收通过）。 */
@Data
public class RequestDTO {
    @NotBlank(message = "requestId 不能为空（幂等必需）")
    private String requestId;
}
