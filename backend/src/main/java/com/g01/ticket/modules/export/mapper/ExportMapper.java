package com.g01.ticket.modules.export.mapper;

import com.g01.ticket.modules.export.dto.TicketExportQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.LinkedHashMap;
import java.util.List;

@Mapper
public interface ExportMapper {

    @Select("""
            <script>
            SELECT t.ticket_no, t.title, c.name AS category_name,
                   t.priority, t.status, t.location,
                   ru.real_name AS reporter_name, au.real_name AS assignee_name,
                   e.group_name AS engineer_group,
                   s.confidence AS suggestion_confidence, s.adopted AS suggestion_adopted,
                   t.score, t.rework_count, c.sla_hours,
                   t.submit_time, t.assign_time, t.finish_time, t.close_time,
                   CASE WHEN t.close_time IS NULL
                        AND t.submit_time &lt; DATE_SUB(NOW(), INTERVAL c.sla_hours HOUR)
                        THEN 1 ELSE 0 END AS overdue
            FROM ticket t
            JOIN ticket_category c ON c.id = t.category_id
            JOIN sys_user ru ON ru.id = t.reporter_id
            LEFT JOIN sys_user au ON au.id = t.assignee_id
            LEFT JOIN engineer e ON e.user_id = t.assignee_id
            LEFT JOIN ai_suggestion s ON s.id = (
                SELECT MAX(s2.id) FROM ai_suggestion s2 WHERE s2.ticket_id = t.id
            )
            <where>
                <if test="q.status != null and q.status != ''">AND t.status = #{q.status}</if>
                <if test="q.categoryId != null">AND t.category_id = #{q.categoryId}</if>
                <if test="q.priority != null">AND t.priority = #{q.priority}</if>
                <if test="q.keyword != null and q.keyword != ''">
                    AND (t.ticket_no LIKE CONCAT('%', #{q.keyword}, '%') OR t.title LIKE CONCAT('%', #{q.keyword}, '%'))
                </if>
                <if test="q.startTime != null">AND t.submit_time &gt;= #{q.startTime}</if>
                <if test="q.endTime != null">AND t.submit_time &lt;= #{q.endTime}</if>
            </where>
            ORDER BY t.create_time DESC, t.id DESC
            LIMIT #{q.limit}
            </script>
            """)
    List<LinkedHashMap<String, Object>> selectTickets(@Param("q") TicketExportQueryDTO q);
}
