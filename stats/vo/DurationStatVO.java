package com.g01.ticket.modules.stats.vo;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "平均处理时长统计")
public class DurationStatVO {

    private long closedCount;
    private BigDecimal avgMinutes;
    private List<DurationGroupVO> groups;
}
