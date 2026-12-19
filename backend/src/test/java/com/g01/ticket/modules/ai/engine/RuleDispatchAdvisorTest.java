package com.g01.ticket.modules.ai.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.g01.ticket.modules.ai.dto.DispatchContext;
import com.g01.ticket.modules.ai.dto.DispatchSuggestion;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.entity.TicketCategory;

class RuleDispatchAdvisorTest {

    private RuleDispatchAdvisor advisor;

    @BeforeEach
    void setUp() {
        advisor = new RuleDispatchAdvisor(new CandidateScorer());
    }

    @Test
    void classifiesTextAndSelectsHighestScoringAvailableEngineer() {
        TicketCategory ac = category(1L, "AC", 1, "空调,不制冷,漏水,异味", 1);
        TicketCategory net = category(2L, "NET", 2, "断网,网络", 1);
        List<Engineer> engineers = List.of(
                engineer(1L, 5L, "张明", "AC,ELEC", 5, 1, 1, "4.80"),
                engineer(2L, 6L, "李强", "AC", 2, 2, 1, "4.60"),   // 满负荷
                engineer(3L, 7L, "王磊", "AC", 5, 0, 0, "4.30"),   // 离岗
                engineer(4L, 8L, "陈洁", "AC", 5, 0, 1, "4.00"));
        Map<Long, BigDecimal> response = new HashMap<>();
        response.put(1L, new BigDecimal("10"));
        response.put(4L, new BigDecimal("40"));
        DispatchContext context = DispatchContext.builder()
                .title("教室空调不制冷")
                .description("漏水，还有异味")
                .categories(List.of(ac, net))
                .engineers(engineers)
                .responseMinutesByEngineerId(response)
                .build();

        DispatchSuggestion result = advisor.suggest(context);

        assertThat(result.getSuggestedCategoryId()).isEqualTo(1L);
        assertThat(result.getCategoryScore()).isEqualByComparingTo("1.0");
        assertThat(result.getCandidates()).hasSize(2);
        assertThat(result.getSuggestedEngineerId()).isEqualTo(4L);
        // 0.35*1 + 0.25*1 + 0.15*(4.0/5) + 0.05*0.6 + 0.20*0.6(未评估中性) = 0.870
        assertThat(result.getEngineerScore()).isEqualByComparingTo("0.870");
        // 0.6*1 + 0.4*0.870 = 0.948
        assertThat(result.getConfidence()).isEqualByComparingTo("0.948");
        assertThat(result.isLowConfidence()).isFalse();
        assertThat(result.getReason()).contains("陈洁", "负载 0/5", "能力评价", "置信度 0.948");
    }

    @Test
    void assessmentScoreChangesRecommendedEngineer() {
        TicketCategory ac = category(1L, "AC", 1, "空调,不制冷", 1);
        Engineer zhang = engineer(1L, 5L, "张明", "AC", 5, 1, 1, "4.80");
        Engineer chen = engineer(4L, 8L, "陈洁", "AC", 5, 0, 1, "4.00");
        Map<Long, BigDecimal> response = new HashMap<>();
        response.put(1L, new BigDecimal("10"));
        response.put(4L, new BigDecimal("40"));
        var builder = DispatchContext.builder()
                .title("教室空调不制冷")
                .description("不制冷")
                .categories(List.of(ac))
                .engineers(List.of(zhang, chen))
                .responseMinutesByEngineerId(response);

        // 调度员给张明极高评价分、陈洁中等：张明胜出
        zhang.setAssessmentScore(new BigDecimal("5.00"));
        chen.setAssessmentScore(new BigDecimal("3.00"));
        DispatchSuggestion high = advisor.suggest(builder.build());
        assertThat(high.getSuggestedEngineerId()).isEqualTo(1L);
        assertThat(high.getReason()).contains("能力评价 5.00");

        // 反过来：张明评价分归零、陈洁满分，推荐立刻切换
        zhang.setAssessmentScore(new BigDecimal("0.00"));
        chen.setAssessmentScore(new BigDecimal("5.00"));
        DispatchSuggestion low = advisor.suggest(builder.build());
        assertThat(low.getSuggestedEngineerId()).isEqualTo(4L);
        assertThat(low.getCandidates().get(0).getAssessmentScoreRaw()).isEqualByComparingTo("5.00");
    }

    @Test
    void categoryTieUsesSortNoThenId() {
        TicketCategory later = category(1L, "AC", 2, "空调", 1);
        TicketCategory earlier = category(2L, "AC", 1, "空调", 1);
        DispatchContext context = DispatchContext.builder()
                .title("空调")
                .description("")
                .categories(List.of(later, earlier))
                .engineers(List.of())
                .build();

        DispatchSuggestion result = advisor.suggest(context);

        assertThat(result.getSuggestedCategoryId()).isEqualTo(2L);
        assertThat(result.getSuggestedEngineerId()).isNull();
        assertThat(result.getConfidence()).isEqualByComparingTo("0.600");
        assertThat(result.isLowConfidence()).isFalse();
        assertThat(result.getReason()).contains("无可用候选");
    }

    @Test
    void engineerTieUsesIdWhenAllOtherCriteriaEqual() {
        TicketCategory ac = category(1L, "AC", 1, "空调", 1);
        Engineer first = engineer(1L, 5L, "张明", "AC", 5, 0, 1, "4.00");
        Engineer second = engineer(2L, 6L, "李强", "AC", 5, 0, 1, "4.00");
        DispatchContext context = DispatchContext.builder()
                .title("空调")
                .description("")
                .categories(List.of(ac))
                .engineers(List.of(second, first))
                .build();

        DispatchSuggestion result = advisor.suggest(context);

        assertThat(result.getCandidates()).hasSize(2);
        assertThat(result.getSuggestedEngineerId()).isEqualTo(1L);
        assertThat(result.getCandidates().get(0).getEngineerId()).isEqualTo(1L);
    }

    @Test
    void noKeywordMatchReturnsEmptyCategoryAndLowConfidence() {
        TicketCategory ac = category(1L, "AC", 1, "空调,不制冷,漏水,异味", 1);
        DispatchContext context = DispatchContext.builder()
                .title("今天天气不错")
                .description("随便说说")
                .categories(List.of(ac))
                .engineers(List.of(engineer(1L, 5L, "张明", "AC", 5, 0, 1, "4.80")))
                .build();

        DispatchSuggestion result = advisor.suggest(context);

        assertThat(result.getSuggestedCategoryId()).isNull();
        assertThat(result.getSuggestedEngineerId()).isNull();
        assertThat(result.getCandidates()).isEmpty();
        assertThat(result.getConfidence()).isEqualByComparingTo("0.000");
        assertThat(result.isLowConfidence()).isTrue();
        assertThat(result.getReason()).startsWith("【低置信】").contains("未命中任何关键词");
    }

    @Test
    void lowClassificationScoreIsMarkedLowConfidence() {
        TicketCategory ac = category(1L, "AC", 1, "空调,不制冷,漏水,滴水,异味,制冷差", 1);
        Map<Long, BigDecimal> response = Map.of(1L, new BigDecimal("10"));
        DispatchContext context = DispatchContext.builder()
                .title("空调")
                .description("")
                .categories(List.of(ac))
                .engineers(List.of(engineer(1L, 5L, "张明", "AC", 5, 0, 1, "4.80")))
                .responseMinutesByEngineerId(response)
                .build();

        DispatchSuggestion result = advisor.suggest(context);

        assertThat(result.getCategoryScore()).isEqualByComparingTo("0.166667");
        // 0.6*(1/6) + 0.4*0.914 = 0.4656 -> 0.466
        assertThat(result.getConfidence()).isEqualByComparingTo("0.466");
        assertThat(result.isLowConfidence()).isTrue();
        assertThat(result.getReason()).startsWith("【低置信】");
    }

    @Test
    void disabledCategoryAndDuplicateKeywordsAreHandled() {
        TicketCategory disabled = category(1L, "AC", 1, "空调", 0);
        TicketCategory enabled = category(2L, "NET", 1, "空调，不制冷,空调", 1);
        DispatchContext context = DispatchContext.builder()
                .title("空调不制冷")
                .description("")
                .categories(List.of(disabled, enabled))
                .engineers(List.of())
                .build();

        DispatchSuggestion result = advisor.suggest(context);

        assertThat(result.getSuggestedCategoryId()).isEqualTo(2L);
        assertThat(result.getCategoryScore()).isEqualByComparingTo("1.0");
        assertThat(result.getMatchedKeywords()).containsExactly("空调", "不制冷");
    }

    @Test
    void responseSpeedUsesFifteenThirtySixtyMinuteThresholdsAndBaseline() {
        TicketCategory ac = category(1L, "AC", 1, "空调", 1);
        Engineer engineer = engineer(1L, 5L, "张明", "AC", 5, 0, 1, "4.80");
        DispatchContext context = DispatchContext.builder()
                .title("空调")
                .description("")
                .categories(List.of(ac))
                .engineers(List.of(engineer))
                .responseMinutesByEngineerId(Map.of(1L, new BigDecimal("20")))
                .build();

        DispatchSuggestion result = advisor.suggest(context);

        assertThat(result.getCandidates()).hasSize(1);
        assertThat(result.getCandidates().get(0).getResponseScore()).isEqualByComparingTo("0.8");
        DispatchContext noHistory = DispatchContext.builder()
                .title("空调")
                .description("")
                .categories(List.of(ac))
                .engineers(List.of(engineer))
                .build();
        assertThat(advisor.suggest(noHistory).getCandidates().get(0).getResponseScore())
                .isEqualByComparingTo("0.5");
    }

    private TicketCategory category(long id, String code, int sortNo, String keywords, int enabled) {
        TicketCategory category = new TicketCategory();
        category.setId(id);
        category.setCode(code);
        category.setName("AC".equals(code) ? "空调" : code);
        category.setSortNo(sortNo);
        category.setKeywords(keywords);
        category.setEnabled(enabled);
        return category;
    }

    private Engineer engineer(long id, long userId, String name, String skills, int capacity, int load,
                              int onDuty, String avgScore) {
        Engineer engineer = new Engineer();
        engineer.setId(id);
        engineer.setUserId(userId);
        engineer.setName(name);
        engineer.setSkills(skills);
        engineer.setCapacity(capacity);
        engineer.setCurrentLoad(load);
        engineer.setOnDuty(onDuty);
        engineer.setAvgScore(new BigDecimal(avgScore));
        return engineer;
    }
}
