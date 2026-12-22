package com.g01.ticket.modules.stats.vo;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class EngineerResponseStat {

    private Long engineerId;
    private BigDecimal avgMinutes;
}
