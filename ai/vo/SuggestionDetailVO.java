package com.g01.ticket.modules.ai.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "最新建议与候选工程师评分")
public class SuggestionDetailVO {

    private Long id;
    private Long ticketId;
    private Long suggestedCategoryId;
    private String suggestedCategoryName;
    private Long suggestedEngineerId;
    private String suggestedEngineerName;
    private BigDecimal confidence;
    private boolean lowConfidence;
    private String reason;
    private Integer adopted;
    private String rejectReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    private List<SuggestionCandidateVO> candidates = new ArrayList<>();
}
