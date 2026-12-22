package com.g01.ticket.modules.ai.vo;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "候选工程师评分明细")
public class SuggestionCandidateVO {

    @Schema(description = "工程师档案 id（engineer.id）")
    private Long engineerId;
    @Schema(description = "对应的系统账号 id（engineer.user_id / sys_user.id）")
    private Long userId;
    private String name;
    private String skills;
    private Integer capacity;
    private Integer currentLoad;
    private Integer onDuty;
    @Schema(description = "调度员评定的能力等级")
    private String skillLevel;
    @Schema(description = "调度员能力评价分 0-5")
    private BigDecimal assessmentScore;
    private BigDecimal skillMatch;
    private BigDecimal idleRate;
    private BigDecimal historyScore;
    private BigDecimal responseScore;
    @Schema(description = "工程师加权得分")
    private BigDecimal engineerScore;
}
