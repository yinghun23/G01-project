package com.g01.ticket.modules.stats.vo;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class AdoptionTotalsVO {

    private long totalCount;
    private long adoptedCount;
    private long rejectedCount;
    private BigDecimal rejectionRate;
}
