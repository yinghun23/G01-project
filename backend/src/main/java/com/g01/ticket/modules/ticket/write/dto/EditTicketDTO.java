package com.g01.ticket.modules.ticket.write.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 调度员编辑工单基础信息。只修改报障内容本身，不改变工单状态、提交人和处理人。
 */
@Data
public class EditTicketDTO {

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

    @NotNull(message = "优先级不能为空")
    @Min(value = 1, message = "优先级只能为1-3")
    @Max(value = 3, message = "优先级只能为1-3")
    private Integer priority;

    /** 前端读到的工单版本号；用于乐观锁，防止覆盖他人的并发修改。 */
    private Integer version;
}
