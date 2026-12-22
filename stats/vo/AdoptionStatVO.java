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
@Schema(description = "建议采纳率统计")
public class AdoptionStatVO {

    @Schema(description = "全局建议总数：包含空建议占位行")
    private long totalCount;
    @Schema(description = "全局采纳数")
    private long adoptedCount;
    @Schema(description = "全局采纳率（百分比，两位小数）")
    private BigDecimal adoptionRate;
    @Schema(description = "全局未采纳（驳回）建议数")
    private long rejectedCount;
    @Schema(description = "全局建议驳回率（百分比，两位小数）")
    private BigDecimal rejectionRate;
    @Schema(description = "按建议分类分组；空建议不归入任何分类")
    private List<AdoptionGroupVO> groups;
}
