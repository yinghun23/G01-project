package com.g01.ticket.modules.ticket.write.service.impl;

import com.g01.ticket.modules.ticket.write.core.TicketRow;
import com.g01.ticket.modules.ticket.write.mapper.TicketWriteMapper;
import com.g01.ticket.modules.ticket.write.service.impl.MyBatisTicketWriteStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 验收评分闭环：把提交人的 1-5 分写进工单，并按该工程师所有已评分工单重算
 * engineer.avg_score。AI 的 CandidateScorer 本来就读 avg_score，因此推荐排序会自动随真实表现变化。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TicketRatingService {

    private final TicketWriteMapper ticketMapper;
    private final MyBatisTicketWriteStore store;

    public void rate(Long ticketId, Integer score) {
        if (ticketId == null || score == null || score < 1 || score > 5) return;
        TicketRow row = store.findById(ticketId);
        if (row == null || row.getAssigneeId() == null) return;
        ticketMapper.updateScore(ticketId, score);
        BigDecimal avg = ticketMapper.avgScoreByAssignee(row.getAssigneeId());
        BigDecimal normalized = (avg == null ? BigDecimal.ZERO : avg).setScale(2, RoundingMode.HALF_UP);
        ticketMapper.updateEngineerAvgScore(row.getAssigneeId(), normalized);
        log.info("验收评分写回 ticketId={} assignee={} score={} avgScore={}",
                ticketId, row.getAssigneeId(), score, normalized);
    }
}
