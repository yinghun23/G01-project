package com.g01.ticket.modules.ai.service;

import java.util.List;

import com.g01.ticket.modules.ai.dto.SuggestPreviewDTO;
import com.g01.ticket.modules.ai.entity.AiSuggestion;
import com.g01.ticket.modules.ai.vo.SuggestionCandidateVO;
import com.g01.ticket.modules.ai.vo.SuggestionDetailVO;
import com.g01.ticket.modules.ai.vo.SuggestionPreviewVO;
import com.g01.ticket.modules.ticket.entity.Ticket;

/**
 * 分派建议服务。B 的工单写流程通过该接口调用 generateOnSubmit / markAdopted / markRejected。
 */
public interface SuggestionService {

    AiSuggestion generateOnSubmit(Ticket ticket);

    int markAdopted(Long ticketId);

    int markRejected(Long ticketId, String reason);

    SuggestionPreviewVO preview(SuggestPreviewDTO dto);

    SuggestionDetailVO getSuggestionDetail(Long ticketId);

    List<SuggestionCandidateVO> getCandidates(Long categoryId);
}
