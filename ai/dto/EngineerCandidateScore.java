package com.g01.ticket.modules.ai.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 单个候选工程师的评分明细。skillMatch 对进入候选池的工程师恒为 1。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EngineerCandidateScore {

    private Long engineerId;
    private Long userId;
    private String name;
    private String skills;
    private Integer capacity;
    private Integer currentLoad;
    private Integer onDuty;
    private BigDecimal avgScore;
    /** 调度员评定的能力等级 */
    private String skillLevel;
    /** 调度员能力评价原始分 0-5 */
    private BigDecimal assessmentScoreRaw;
    private BigDecimal skillMatch;
    private BigDecimal idleRate;
    private BigDecimal historyScore;
    private BigDecimal responseScore;
    /** 能力评价归一化得分 0-1 */
    private BigDecimal assessmentScore;
    private BigDecimal engineerScore;
}
