package com.g01.ticket.modules.ticket.query.dto;

import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import com.g01.ticket.common.page.PageQuery;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工单分页查询条件。只包含业务筛选条件，不提供 userId/reporterId，数据范围由 Service 注入。
 * 分页参数继承仓库统一的 PageQuery；C 部分在 Service 中把 pageSize 上限收口到 50。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "工单分页查询条件")
public class TicketPageQueryDTO extends PageQuery {

    @Schema(description = "状态：SUBMITTED/AI_SUGGESTED/ASSIGNED/PROCESSING/CLOSED")
    private String status;

    @Positive(message = "categoryId 必须为正数")
    @Schema(description = "分类 id")
    private Long categoryId;

    @Min(value = 1, message = "priority 只能是 1、2、3")
    @Max(value = 3, message = "priority 只能是 1、2、3")
    @Schema(description = "优先级：1低 2中 3高")
    private Integer priority;

    @Size(max = 100, message = "keyword 长度不能超过100")
    @Schema(description = "关键字，同时匹配工单号和标题")
    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "提交时间起点（闭区间），格式 yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "提交时间终点（闭区间），格式 yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

}
