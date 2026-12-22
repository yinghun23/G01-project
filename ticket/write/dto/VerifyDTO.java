package com.g01.ticket.modules.ticket.write.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 验收通过：可同时给工程师打 1-5 分，用于重算历史平均评分。 */
@Data
@Schema(description = "验收通过请求")
public class VerifyDTO {

    @NotBlank(message = "requestId 不能为空（幂等必需）")
    private String requestId;

    @Schema(description = "验收评分 1-5，留空则不评分", example = "5")
    @Min(value = 1, message = "评分需在 1-5 之间")
    @Max(value = 5, message = "评分需在 1-5 之间")
    private Integer score;
}
