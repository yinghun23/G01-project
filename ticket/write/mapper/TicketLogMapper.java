package com.g01.ticket.modules.ticket.write.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 状态日志与处理记录写入。字段全部对齐真实 schema：
 * ticket_status_log 有 from_status/to_status/operator_id/operator_role/remark，没有 operation 列；
 * ticket_record 用 action 列（不是 operation）。
 */
@Mapper
public interface TicketLogMapper {

    @Insert("INSERT INTO ticket_status_log(ticket_id, from_status, to_status, "
            + "operator_id, operator_role, remark) "
            + "VALUES(#{ticketId}, #{fromStatus}, #{toStatus}, "
            + "#{operatorId}, #{operatorRole}, #{remark})")
    int insertStatusLog(@Param("ticketId") Long ticketId,
                        @Param("fromStatus") String fromStatus,
                        @Param("toStatus") String toStatus,
                        @Param("operatorId") Long operatorId,
                        @Param("operatorRole") String operatorRole,
                        @Param("remark") String remark);

    @Insert("INSERT INTO ticket_record(ticket_id, action, operator_id, content) "
            + "VALUES(#{ticketId}, #{action}, #{operatorId}, #{content})")
    int insertRecord(@Param("ticketId") Long ticketId,
                     @Param("action") String action,
                     @Param("operatorId") Long operatorId,
                     @Param("content") String content);
}
