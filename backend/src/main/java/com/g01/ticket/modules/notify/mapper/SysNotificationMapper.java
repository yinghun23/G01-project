package com.g01.ticket.modules.notify.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.g01.ticket.modules.notify.entity.SysNotification;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface SysNotificationMapper extends BaseMapper<SysNotification> {

    @Update("UPDATE sys_notification SET is_read = 1 WHERE id = #{id} AND user_id = #{userId}")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE sys_notification SET is_read = 1 WHERE user_id = #{userId} AND is_read = 0")
    int markAllRead(@Param("userId") Long userId);

    /** 超时未关闭工单：submit_time 早于 分类 SLA 小时数之前（仅云库 profile 的定时任务调用）。 */
    @Select("SELECT t.id AS ticketId, t.title AS title, t.reporter_id AS reporterId, "
            + "t.assignee_id AS assigneeId, c.sla_hours AS slaHours "
            + "FROM ticket t JOIN ticket_category c ON c.id = t.category_id "
            + "WHERE t.status <> 'CLOSED' "
            + "AND t.submit_time < DATE_SUB(NOW(), INTERVAL c.sla_hours HOUR)")
    List<Map<String, Object>> findOverdueTickets();

    /** 同一工单的超时预警 24 小时内只发一次，避免定时扫描刷屏。 */
    @Select("SELECT COUNT(*) FROM sys_notification WHERE type = 'OVERDUE' "
            + "AND ticket_id = #{ticketId} AND create_time > DATE_SUB(NOW(), INTERVAL 1 DAY)")
    long countRecentOverdue(@Param("ticketId") Long ticketId);
}
