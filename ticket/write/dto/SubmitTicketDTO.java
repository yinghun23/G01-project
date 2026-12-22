package com.g01.ticket.modules.ticket.write.dto;

import com.g01.ticket.modules.ticket.write.core.TicketCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 提交工单，字段对齐真实 schema。 */
@Data
public class SubmitTicketDTO {
    @NotBlank(message = "requestId 不能为空（幂等必需）")
    private String requestId;

    @NotBlank(message = "标题不能为空")
    @Size(max = 100, message = "标题长度不能超过100")
    private String title;

    @NotBlank(message = "描述不能为空")
    private String description;

    @NotBlank(message = "地点不能为空")
    @Size(max = 100, message = "地点长度不能超过100")
    private String location;

    @NotNull(message = "分类不能为空")
    private Long categoryId;

    private Integer priority;

    public TicketCommand toCommand() {
        return new TicketCommand()
                .op(com.g01.ticket.modules.ticket.write.core.TicketOperation.SUBMIT)
                .req(requestId).title(title).description(description)
                .location(location).category(categoryId).priority(priority);
    }
}
