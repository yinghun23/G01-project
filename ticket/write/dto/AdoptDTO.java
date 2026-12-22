package com.g01.ticket.modules.ticket.write.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 采纳建议。 */
@Data
public class AdoptDTO {
    @NotBlank(message = "requestId 不能为空（幂等必需）")
    private String requestId;

    @NotNull(message = "engineerId 不能为空（建议工程师userId）")
    private Long engineerId;
}
