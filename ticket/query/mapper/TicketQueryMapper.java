package com.g01.ticket.modules.ticket.query.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.query.dto.TicketPageQueryDTO;
import com.g01.ticket.modules.ticket.query.vo.RecordVO;
import com.g01.ticket.modules.ticket.query.vo.StatusLogVO;
import com.g01.ticket.modules.ticket.query.vo.TicketDetailVO;
import com.g01.ticket.modules.ticket.query.vo.TicketListItemVO;

/**
 * C 部分工单查询 Mapper。使用独立的 TicketQueryMapper 名称，避免与 B 后续的工单写 Mapper 重名。
 */
@Mapper
public interface TicketQueryMapper extends BaseMapper<Ticket> {

    IPage<TicketListItemVO> selectTicketPage(Page<TicketListItemVO> page,
                                             @Param("query") TicketPageQueryDTO query,
                                             @Param("reporterId") Long reporterId,
                                             @Param("assigneeId") Long assigneeId);

    TicketDetailVO selectDetail(@Param("id") Long id);

    List<RecordVO> selectRecords(@Param("ticketId") Long ticketId);

    List<StatusLogVO> selectStatusLogs(@Param("ticketId") Long ticketId);
}
