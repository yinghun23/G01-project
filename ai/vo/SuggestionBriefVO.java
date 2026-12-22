package com.g01.ticket.modules.ai.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "工单详情中的最新建议摘要")
public class SuggestionBriefVO {

    private Long id;
    private Long suggestedCategoryId;
    private String suggestedCategoryName;
    private Long suggestedEngineerId;
    private String suggestedEngineerName;
    private BigDecimal confidence;
    private String reason;
    private Integer adopted;
    private String rejectReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
