package com.g01.ticket.modules.ai.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.g01.ticket.modules.ai.dto.EngineerCandidateScore;
import com.g01.ticket.modules.master.entity.Engineer;

/**
 * 候选工程师过滤与评分。被 RuleDispatchAdvisor 与人工派单候选查询共用。
 */
@Component
public class CandidateScorer {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal FIVE = new BigDecimal("5");
    private static final BigDecimal W_SKILL = new BigDecimal("0.35");
    private static final BigDecimal W_IDLE = new BigDecimal("0.25");
    private static final BigDecimal W_HISTORY = new BigDecimal("0.15");
    private static final BigDecimal W_RESPONSE = new BigDecimal("0.05");
    /** 调度员能力评价分权重：评价分参与候选排序，改能力即改 AI 推荐 */
    private static final BigDecimal W_ASSESSMENT = new BigDecimal("0.20");
    /** 未评估时的中性分（3.00/5） */
    private static final BigDecimal NEUTRAL_ASSESSMENT = new BigDecimal("0.6");
    private static final int SCALE = 6;

    public List<EngineerCandidateScore> score(String categoryCode, List<Engineer> engineers,
                                               Map<Long, BigDecimal> responseMinutesByEngineerId) {
        List<EngineerCandidateScore> result = new ArrayList<>();
        if (categoryCode == null || categoryCode.isBlank() || engineers == null) {
            return result;
        }
        for (Engineer engineer : engineers) {
            if (engineer == null) {
                continue;
            }
            if (!Integer.valueOf(1).equals(engineer.getOnDuty())) {
                continue;
            }
            Integer capacity = engineer.getCapacity();
            Integer load = engineer.getCurrentLoad() == null ? 0 : engineer.getCurrentLoad();
            if (capacity == null || capacity <= 0 || load >= capacity) {
                continue;
            }
            if (!hasSkill(engineer.getSkills(), categoryCode)) {
                continue;
            }

            BigDecimal idleRate = ONE.subtract(BigDecimal.valueOf(load)
                            .divide(BigDecimal.valueOf(capacity), SCALE, RoundingMode.HALF_UP))
                    .max(ZERO).min(ONE);
            BigDecimal historyScore = engineer.getAvgScore() == null
                    ? ZERO
                    : engineer.getAvgScore().divide(FIVE, SCALE, RoundingMode.HALF_UP)
                    .max(ZERO).min(ONE);
            BigDecimal responseScore = responseScore(
                    responseMinutesByEngineerId == null || engineer.getId() == null
                            ? null : responseMinutesByEngineerId.get(engineer.getId()));
            BigDecimal assessmentScore = engineer.getAssessmentScore() == null
                    ? NEUTRAL_ASSESSMENT
                    : engineer.getAssessmentScore().divide(FIVE, SCALE, RoundingMode.HALF_UP)
                    .max(ZERO).min(ONE);
            BigDecimal engineerScore = W_SKILL.multiply(ONE)
                    .add(W_IDLE.multiply(idleRate))
                    .add(W_HISTORY.multiply(historyScore))
                    .add(W_RESPONSE.multiply(responseScore))
                    .add(W_ASSESSMENT.multiply(assessmentScore))
                    .setScale(SCALE, RoundingMode.HALF_UP);

            result.add(EngineerCandidateScore.builder()
                    .engineerId(engineer.getId())
                    .userId(engineer.getUserId())
                    .name(engineer.getName())
                    .skills(engineer.getSkills())
                    .capacity(capacity)
                    .currentLoad(load)
                    .onDuty(engineer.getOnDuty())
                    .avgScore(engineer.getAvgScore())
                    .skillLevel(engineer.getSkillLevel())
                    .assessmentScoreRaw(engineer.getAssessmentScore())
                    .skillMatch(ONE)
                    .idleRate(idleRate)
                    .historyScore(historyScore)
                    .responseScore(responseScore)
                    .assessmentScore(assessmentScore)
                    .engineerScore(engineerScore)
                    .build());
        }

        result.sort(Comparator
                .comparing(EngineerCandidateScore::getEngineerScore, Comparator.reverseOrder())
                .thenComparing(c -> c.getCurrentLoad() == null ? 0 : c.getCurrentLoad())
                .thenComparing(c -> c.getAvgScore() == null ? ZERO : c.getAvgScore(), Comparator.reverseOrder())
                .thenComparing(c -> c.getEngineerId() == null ? Long.MAX_VALUE : c.getEngineerId()));
        return result;
    }

    private boolean hasSkill(String skills, String categoryCode) {
        if (skills == null || skills.isBlank()) {
            return false;
        }
        return Arrays.stream(skills.split(","))
                .map(String::trim)
                .anyMatch(skill -> skill.equalsIgnoreCase(categoryCode));
    }

    private BigDecimal responseScore(BigDecimal avgMinutes) {
        if (avgMinutes == null) {
            return new BigDecimal("0.5");
        }
        if (avgMinutes.compareTo(new BigDecimal("15")) <= 0) {
            return ONE;
        }
        if (avgMinutes.compareTo(new BigDecimal("30")) <= 0) {
            return new BigDecimal("0.8");
        }
        if (avgMinutes.compareTo(new BigDecimal("60")) <= 0) {
            return new BigDecimal("0.6");
        }
        return new BigDecimal("0.4");
    }
}
