package com.g01.ticket.modules.ai.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.entity.TicketCategory;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 引擎输入：SuggestionService 负责预取只读数据并装填，引擎本身纯内存、无写操作。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispatchContext {

    private String title;
    private String description;
    private List<TicketCategory> categories;
    private List<Engineer> engineers;
    /** engineer.id -> 近 30 天平均接单响应分钟数（无历史则不存在该 key）。 */
    private Map<Long, BigDecimal> responseMinutesByEngineerId;
}
