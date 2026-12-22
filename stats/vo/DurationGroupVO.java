package com.g01.ticket.modules.stats.vo;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "按分类统计的平均处理时长")
public class DurationGroupVO {

    private Long categoryId;
    private String categoryName;
    private long closedCount;
    private BigDecimal avgMinutes;
}
