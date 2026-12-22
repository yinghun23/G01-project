package com.g01.ticket.modules.ticket.write.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 处理结果/追加记录。 */
@Data
public class ResultDTO {
    @NotBlank(message = "requestId 不能为空（幂等必需）")
    private String requestId;

    @NotBlank(message = "内容不能为空")
    @Size(max = 500, message = "内容长度不能超过500")
    private String content;
}
