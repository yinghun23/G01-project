package com.g01.ticket.modules.ai.vo;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "建议预览结果")
public class SuggestionPreviewVO {

    private Long suggestedCategoryId;
    private String suggestedCategoryName;
    private BigDecimal categoryScore;
    private List<String> matchedKeywords;
    private Long suggestedEngineerId;
    private String suggestedEngineerName;
    private BigDecimal engineerScore;
    private BigDecimal confidence;
    private boolean lowConfidence;
    private String reason;
    private List<SuggestionCandidateVO> candidates;
}
