package com.g01.ticket.modules.ai.dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispatchSuggestion {

    private Long suggestedCategoryId;
    private String suggestedCategoryCode;
    private String suggestedCategoryName;
    private BigDecimal categoryScore;
    private List<String> matchedKeywords;

    private Long suggestedEngineerId;
    private String suggestedEngineerName;
    private BigDecimal engineerScore;
    private BigDecimal confidence;
    private boolean lowConfidence;
    private String reason;

    private List<EngineerCandidateScore> candidates;
}
