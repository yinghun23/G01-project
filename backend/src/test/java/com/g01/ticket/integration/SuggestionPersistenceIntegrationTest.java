package com.g01.ticket.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.g01.ticket.modules.ai.service.SuggestionService;
import com.g01.ticket.modules.ai.entity.AiSuggestion;
import com.g01.ticket.modules.ai.mapper.AiSuggestionMapper;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.query.mapper.TicketQueryMapper;

@SpringBootTest
@ActiveProfiles("h2")
@Transactional
class SuggestionPersistenceIntegrationTest {

    @Autowired
    private SuggestionService suggestionService;
    @Autowired
    private TicketQueryMapper ticketMapper;
    @Autowired
    private AiSuggestionMapper aiSuggestionMapper;

    @Test
    void generateOnSubmitPersistsSuggestionForNewTicket() {
        Ticket ticket = new Ticket();
        ticket.setTicketNo("T-TEST-001");
        ticket.setTitle("测试教室空调不制冷");
        ticket.setDescription("空调不制冷，漏水，有异味");
        ticket.setLocation("测试教室");
        ticket.setCategoryId(1L);
        ticket.setPriority(2);
        ticket.setReporterId(1L);
        ticket.setStatus("SUBMITTED");
        ticket.setReworkCount(0);
        ticket.setRequestId("test-request-001");
        ticket.setVersion(0);
        LocalDateTime now = LocalDateTime.of(2026, 12, 16, 18, 0);
        ticket.setSubmitTime(now);
        ticket.setCreateTime(now);
        ticket.setUpdateTime(now);
        ticketMapper.insert(ticket);
        assertThat(ticket.getId()).isNotNull();

        AiSuggestion result = suggestionService.generateOnSubmit(ticket);

        assertThat(result.getId()).isNotNull();
        assertThat(result.getTicketId()).isEqualTo(ticket.getId());
        assertThat(result.getSuggestedCategoryId()).isEqualTo(1L);
        assertThat(result.getSuggestedEngineerId()).isNotNull();
        assertThat(result.getConfidence()).isBetween(new BigDecimal("0.000"), new BigDecimal("1.000"));
        assertThat(result.getAdopted()).isZero();
        assertThat(result.getReason()).contains("空调");

        AiSuggestion persisted = aiSuggestionMapper.selectOne(new LambdaQueryWrapper<AiSuggestion>()
                .eq(AiSuggestion::getTicketId, ticket.getId())
                .orderByDesc(AiSuggestion::getId)
                .last("LIMIT 1"));
        assertThat(persisted).isNotNull();
        assertThat(persisted.getSuggestedCategoryId()).isEqualTo(1L);
    }

    @Test
    void markAdoptedSkipsDegradedEmptySuggestionAndMarkRejectedWritesReason() {
        assertThat(suggestionService.markAdopted(15L)).isZero();

        int updated = suggestionService.markRejected(15L, "模拟驳回降级建议");
        assertThat(updated).isEqualTo(1);
        AiSuggestion persisted = aiSuggestionMapper.selectOne(new LambdaQueryWrapper<AiSuggestion>()
                .eq(AiSuggestion::getTicketId, 15L)
                .orderByDesc(AiSuggestion::getId)
                .last("LIMIT 1"));
        assertThat(persisted.getAdopted()).isZero();
        assertThat(persisted.getRejectReason()).isEqualTo("模拟驳回降级建议");
    }
}
