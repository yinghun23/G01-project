package com.g01.ticket.modules.master.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
@Schema(description = "工程师容量调整")
public class EngineerCapacityDTO {

    @Schema(description = "可同时处理的工单上限", example = "5")
    @Min(value = 1, message = "容量不能小于 1")
    @Max(value = 50, message = "容量不能超过 50")
    private Integer capacity;
}
