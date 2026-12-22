package com.g01.ticket.modules.stats.vo;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class DurationTotalsVO {

    private long closedCount;
    private BigDecimal avgMinutes;
}
