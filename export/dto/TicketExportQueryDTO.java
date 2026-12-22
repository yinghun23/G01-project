package com.g01.ticket.modules.export.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@Schema(description = "工单报表筛选条件（与工单列表一致）")
public class TicketExportQueryDTO {

    private String status;
    private Long categoryId;
    private Integer priority;
    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    @Min(value = 1, message = "limit 最小为 1")
    @Max(value = 5000, message = "单次最多导出 5000 条")
    private int limit = 5000;
}
