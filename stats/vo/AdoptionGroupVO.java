package com.g01.ticket.modules.stats.vo;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "按分类统计的建议采纳率与驳回率")
public class AdoptionGroupVO {

    private Long categoryId;
    private String categoryName;
    private long totalCount;
    private long adoptedCount;
    private BigDecimal adoptionRate;
    private long rejectedCount;
    private BigDecimal rejectionRate;
}
