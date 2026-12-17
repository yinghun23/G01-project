package com.g01.ticket.modules.ai.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.modules.ai.dto.DispatchContext;
import com.g01.ticket.modules.ai.engine.CandidateScorer;
import com.g01.ticket.modules.ai.engine.DispatchAdvisor;
import com.g01.ticket.modules.ai.entity.AiSuggestion;
import com.g01.ticket.modules.ai.mapper.AiSuggestionMapper;
import com.g01.ticket.modules.master.mapper.EngineerMapper;
import com.g01.ticket.modules.master.mapper.TicketCategoryMapper;
import com.g01.ticket.modules.stats.mapper.StatsMapper;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.query.mapper.TicketQueryMapper;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class SuggestionServiceTest {

    @Mock
    private DispatchAdvisor dispatchAdvisor;
    @Mock
    private CandidateScorer candidateScorer;
    @Mock
    private TicketCategoryMapper ticketCategoryMapper;
    @Mock
    private EngineerMapper engineerMapper;
    @Mock
    private AiSuggestionMapper aiSuggestionMapper;
    @Mock
    private TicketQueryMapper ticketQueryMapper;
    @Mock
    private StatsMapper statsMapper;

    @InjectMocks
    private SuggestionServiceImpl suggestionService;

    @Test
    void generateOnSubmitDegradesToEmptySuggestionWhenEngineThrows() {
        when(ticketCategoryMapper.selectList(any(Wrapper.class))).thenReturn(Collections.emptyList());
        when(engineerMapper.selectList(any(Wrapper.class))).thenReturn(Collections.emptyList());
        when(statsMapper.selectEngineerResponseStats()).thenReturn(Collections.emptyList());
        when(dispatchAdvisor.suggest(any(DispatchContext.class)))
                .thenThrow(new IllegalStateException("boom"));

        Ticket ticket = new Ticket();
        ticket.setId(99L);
        ticket.setTitle("空调不制冷");
        ticket.setDescription("漏水");

        AiSuggestion result = suggestionService.generateOnSubmit(ticket);

        ArgumentCaptor<AiSuggestion> captor = ArgumentCaptor.forClass(AiSuggestion.class);
        verify(aiSuggestionMapper).insert(captor.capture());
        AiSuggestion saved = captor.getValue();
        assertThat(saved.getTicketId()).isEqualTo(99L);
        assertThat(saved.getSuggestedCategoryId()).isNull();
        assertThat(saved.getSuggestedEngineerId()).isNull();
        assertThat(saved.getConfidence()).isEqualByComparingTo("0.000");
        assertThat(saved.getAdopted()).isZero();
        assertThat(saved.getRejectReason()).isNull();
        assertThat(saved.getReason()).startsWith("建议引擎降级：IllegalStateException");
        assertThat(result).isSameAs(saved);
    }

    @Test
    void markAdoptedReturnsZeroForEmptyDegradedSuggestion() {
        AiSuggestion empty = new AiSuggestion();
        empty.setId(15L);
        empty.setTicketId(15L);
        empty.setSuggestedCategoryId(null);
        empty.setSuggestedEngineerId(null);
        when(aiSuggestionMapper.selectOne(any(Wrapper.class))).thenReturn(empty);

        int result = suggestionService.markAdopted(15L);

        assertThat(result).isZero();
        verify(aiSuggestionMapper, never()).update(any(), any());
    }

    @Test
    void markRejectedRequiresNonBlankReason() {
        boolean thrown = false;
        try {
            suggestionService.markRejected(1L, " ");
        } catch (BizException ex) {
            thrown = true;
            assertThat(ex.getCode()).isEqualTo(400);
        }
        assertThat(thrown).isTrue();
    }
}
