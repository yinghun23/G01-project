package com.g01.ticket.modules.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "建议预览请求")
public class SuggestPreviewDTO {

    @NotBlank(message = "标题不能为空")
    @Size(max = 100, message = "标题长度不能超过100")
    @Schema(description = "工单标题", requiredMode = Schema.RequiredMode.REQUIRED)
    private String title;

    @NotBlank(message = "描述不能为空")
    @Size(max = 3000, message = "描述长度不能超过3000")
    @Schema(description = "工单描述", requiredMode = Schema.RequiredMode.REQUIRED)
    private String description;
}
