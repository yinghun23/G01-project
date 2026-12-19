package com.g01.ticket.modules.master.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "工程师能力评估调整")
public class AssessmentUpdateDTO {

    @Schema(description = "能力等级 JUNIOR/MIDDLE/SENIOR/EXPERT")
    @Pattern(regexp = "JUNIOR|MIDDLE|SENIOR|EXPERT", message = "能力等级不合法")
    private String skillLevel;

    @Schema(description = "从业年限")
    @Min(value = 0, message = "从业年限不能小于 0")
    @Max(value = 50, message = "从业年限不能超过 50")
    private Integer experienceYears;

    @Schema(description = "技能编码，逗号分隔；不传表示不修改")
    @Size(max = 255, message = "技能编码不能超过 255 字符")
    private String skills;

    @Schema(description = "能力评价分 0-5，参与 AI 候选打分")
    @DecimalMin(value = "0.00", message = "评价分不能小于 0")
    @DecimalMax(value = "5.00", message = "评价分不能大于 5")
    private BigDecimal assessmentScore;

    @Schema(description = "调度员评语")
    @Size(max = 500, message = "评语不能超过 500 字符")
    private String evaluation;
}
