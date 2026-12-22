package com.g01.ticket.modules.stats.vo;

import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "统计概览")
public class StatsOverviewVO {

    private long totalTickets;
    private long todayNew;
    private long overdueCount;
    @Schema(description = "各状态工单数，缺失状态补 0")
    private Map<String, Long> statusCounts;
}
