package com.g01.ticket.modules.ticket.query.service;

import java.util.List;

import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.modules.ticket.query.dto.TicketPageQueryDTO;
import com.g01.ticket.modules.ticket.query.vo.RecordVO;
import com.g01.ticket.modules.ticket.query.vo.StatusLogVO;
import com.g01.ticket.modules.ticket.query.vo.TicketDetailVO;
import com.g01.ticket.modules.ticket.query.vo.TicketListItemVO;

public interface TicketQueryService {

    PageResult<TicketListItemVO> list(TicketPageQueryDTO query);

    PageResult<TicketListItemVO> mine(TicketPageQueryDTO query);

    TicketDetailVO detail(Long id);

    List<StatusLogVO> statusLogs(Long id);

    List<RecordVO> records(Long id);
}
