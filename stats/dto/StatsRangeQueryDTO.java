package com.g01.ticket.modules.stats.dto;

import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "统计时间范围（闭区间）")
public class StatsRangeQueryDTO {

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "开始时间，格式 yyyy-MM-dd HH:mm:ss", example = "2026-12-01 00:00:00")
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "结束时间，格式 yyyy-MM-dd HH:mm:ss", example = "2026-12-31 23:59:59")
    private LocalDateTime endTime;
}
