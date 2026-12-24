package com.g01.ticket.modules.ai.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.g01.ticket.modules.ai.dto.DispatchContext;
import com.g01.ticket.modules.ai.dto.DispatchSuggestion;
import com.g01.ticket.modules.ai.dto.EngineerCandidateScore;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.entity.TicketCategory;

/**
 * 本地规则实现：纯内存计算、无状态、不访问外网。公式见 C 部分方案 6.2。
 */
@Component
public class RuleDispatchAdvisor implements DispatchAdvisor {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal CATEGORY_WEIGHT = new BigDecimal("0.6");
    private static final BigDecimal ENGINEER_WEIGHT = new BigDecimal("0.4");
    private static final BigDecimal LOW_CONFIDENCE_THRESHOLD = new BigDecimal("0.6");
    private static final int MAX_REASON_CHARS = 500;
    /**
     * 常见口语表达 → 分类关键词的归一化映射。
     * 只做少量领域同义词补充，不改变“命中关键词数 / 分类关键词总数”的既有打分口径。
     */
    private static final Map<String, String> SYNONYMS = Map.ofEntries(
            Map.entry("没网", "断网"),
            Map.entry("没网络", "断网"),
            Map.entry("上不了网", "断网"),
            Map.entry("无法上网", "断网"),
            Map.entry("连不上网", "断网"),
            Map.entry("无线", "wifi"),
            Map.entry("无线路由", "路由"),
            Map.entry("不凉", "不制冷"),
            Map.entry("没电", "断电"),
            Map.entry("停电", "断电"),
            Map.entry("跳电", "跳闸"),
            Map.entry("水龙头", "水管"),
            Map.entry("下水道", "水管"));

    private final CandidateScorer candidateScorer;

    public RuleDispatchAdvisor(CandidateScorer candidateScorer) {
        this.candidateScorer = candidateScorer;
    }

    @Override
    public DispatchSuggestion suggest(DispatchContext context) {
        if (context == null) {
            throw new IllegalArgumentException("dispatch context must not be null");
        }
        String text = normalize(context.getTitle()) + normalize(context.getDescription());
        text = expandSynonyms(text);
        CategoryClassification classification = classify(text, context.getCategories());
        List<EngineerCandidateScore> candidates = classification.category == null
                ? List.of()
                : candidateScorer.score(classification.category.getCode(), context.getEngineers(),
                context.getResponseMinutesByEngineerId());

        BigDecimal confidence;
        EngineerCandidateScore selected = candidates.isEmpty() ? null : candidates.get(0);
        BigDecimal engineerScore;
        if (selected == null) {
            engineerScore = ZERO;
            confidence = CATEGORY_WEIGHT.multiply(classification.score).setScale(3, RoundingMode.HALF_UP);
        } else {
            engineerScore = selected.getEngineerScore();
            confidence = CATEGORY_WEIGHT.multiply(classification.score)
                    .add(ENGINEER_WEIGHT.multiply(engineerScore))
                    .setScale(3, RoundingMode.HALF_UP);
        }
        boolean low = confidence.compareTo(LOW_CONFIDENCE_THRESHOLD) < 0;
        String reason = buildReason(classification, selected, confidence, low);

        return DispatchSuggestion.builder()
                .suggestedCategoryId(classification.category == null ? null : classification.category.getId())
                .suggestedCategoryCode(classification.category == null ? null : classification.category.getCode())
                .suggestedCategoryName(classification.category == null ? null : classification.category.getName())
                .categoryScore(classification.score)
                .matchedKeywords(classification.matchedKeywords)
                .suggestedEngineerId(selected == null ? null : selected.getEngineerId())
                .suggestedEngineerName(selected == null ? null : selected.getName())
                .engineerScore(engineerScore)
                .confidence(confidence)
                .lowConfidence(low)
                .reason(reason)
                .candidates(candidates)
                .build();
    }

    private CategoryClassification classify(String text, List<TicketCategory> categories) {
        TicketCategory best = null;
        BigDecimal bestScore = ZERO;
        List<String> bestMatched = List.of();
        if (categories == null) {
            return new CategoryClassification(null, ZERO, List.of());
        }
        List<TicketCategory> sorted = new ArrayList<>(categories);
        sorted.sort(Comparator
                .comparing((TicketCategory c) -> c.getSortNo() == null ? Integer.MAX_VALUE : c.getSortNo())
                .thenComparing(c -> c.getId() == null ? Long.MAX_VALUE : c.getId()));
        for (TicketCategory category : sorted) {
            if (category == null || !Integer.valueOf(1).equals(category.getEnabled())) {
                continue;
            }
            List<String> keywords = parseKeywords(category.getKeywords());
            if (keywords.isEmpty()) {
                continue;
            }
            List<String> matched = new ArrayList<>();
            for (String keyword : keywords) {
                String normalizedKeyword = normalize(keyword);
                if (!normalizedKeyword.isEmpty() && text.contains(normalizedKeyword)
                        && !matched.contains(keyword)) {
                    matched.add(keyword);
                }
            }
            BigDecimal score = new BigDecimal(matched.size())
                    .divide(BigDecimal.valueOf(keywords.size()), 6, RoundingMode.HALF_UP);
            if (score.compareTo(bestScore) > 0) {
                best = category;
                bestScore = score;
                bestMatched = matched;
            }
        }
        if (best == null || bestScore.compareTo(ZERO) <= 0) {
            return new CategoryClassification(null, ZERO, List.of());
        }
        return new CategoryClassification(best, bestScore, bestMatched);
    }

    private List<String> parseKeywords(String raw) {
        List<String> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        String[] parts = raw.replace("，", ",").split(",");
        Set<String> seen = new LinkedHashSet<>();
        for (String part : parts) {
            String keyword = part.trim();
            if (keyword.isEmpty()) {
                continue;
            }
            String normalized = normalize(keyword);
            if (!normalized.isEmpty() && seen.add(normalized)) {
                result.add(keyword);
            }
        }
        return result;
    }

    private static String normalize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length());
        value.codePoints().forEach(cp -> {
            if (Character.isLetterOrDigit(cp)) {
                builder.appendCodePoint(Character.toLowerCase(cp));
            }
        });
        return builder.toString().toLowerCase(Locale.ROOT);
    }

    /** 在保留原文的基础上补充常见同义表达，让关键词分类对口语描述更友好。 */
    private static String expandSynonyms(String text) {
        StringBuilder expanded = new StringBuilder(text);
        for (Map.Entry<String, String> entry : SYNONYMS.entrySet()) {
            if (text.contains(entry.getKey())) {
                expanded.append(' ').append(entry.getValue());
            }
        }
        return expanded.toString();
    }

    private String buildReason(CategoryClassification classification, EngineerCandidateScore selected,
                               BigDecimal confidence, boolean low) {
        StringBuilder reason = new StringBuilder();
        if (low) {
            reason.append("【低置信】");
        }
        if (classification.category == null) {
            reason.append("分类：未命中任何关键词（分类得分 0.000）；");
        } else {
            reason.append("分类：").append(classification.category.getName()).append("（命中关键词 ")
                    .append(String.join("、", classification.matchedKeywords))
                    .append("；分类得分 ").append(format(classification.score)).append("）；");
        }
        if (selected == null) {
            reason.append("工程师：无可用候选（需同时在岗、未满负荷且技能匹配）")
                    .append("；工程师得分 0.000；");
        } else {
            reason.append("工程师：").append(selected.getName())
                    .append("（技能匹配 ").append(classification.category == null ? "-" : classification.category.getCode())
                    .append("；负载 ").append(selected.getCurrentLoad()).append("/").append(selected.getCapacity())
                    .append("；历史评分 ").append(selected.getAvgScore() == null ? "0.00" : selected.getAvgScore().setScale(2, RoundingMode.HALF_UP))
                    .append("/5→").append(format(selected.getHistoryScore()))
                    .append("；响应速度 ").append(format(selected.getResponseScore()))
                    .append("；能力评价 ").append(selected.getAssessmentScoreRaw() == null ? "未评估" : selected.getAssessmentScoreRaw().setScale(2, RoundingMode.HALF_UP).toPlainString())
                    .append("/5→").append(format(selected.getAssessmentScore()))
                    .append("；工程师得分 ").append(format(selected.getEngineerScore())).append("）；");
        }
        reason.append("置信度 ").append(format(confidence));
        return truncate(reason.toString());
    }

    private static String format(BigDecimal value) {
        return (value == null ? ZERO : value).setScale(3, RoundingMode.HALF_UP).toPlainString();
    }

    private static String truncate(String value) {
        if (value.length() <= MAX_REASON_CHARS) {
            return value;
        }
        return value.substring(0, MAX_REASON_CHARS - 1) + "…";
    }

    private record CategoryClassification(TicketCategory category, BigDecimal score, List<String> matchedKeywords) {
    }
}
