package com.g01.ticket.modules.master.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 工程师能力评估留痕：每次调度员调整能力/评价都记录前后值。
 */
@Data
@TableName("engineer_assessment_log")
public class EngineerAssessmentLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long engineerId;

    private Long operatorId;

    private String operatorName;

    private String skillLevelBefore;

    private String skillLevelAfter;

    private BigDecimal assessmentScoreBefore;

    private BigDecimal assessmentScoreAfter;

    private Integer experienceYearsBefore;

    private Integer experienceYearsAfter;

    private String skillsBefore;

    private String skillsAfter;

    private String evaluation;

    private String changeSummary;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
