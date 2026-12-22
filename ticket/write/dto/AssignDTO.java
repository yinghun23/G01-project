package com.g01.ticket.modules.ticket.write.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 人工派单/改派。 */
@Data
public class AssignDTO {
    @NotBlank(message = "requestId 不能为空（幂等必需）")
    private String requestId;

    @NotNull(message = "engineerId 不能为空")
    private Long engineerId;

    private String reason;
}
