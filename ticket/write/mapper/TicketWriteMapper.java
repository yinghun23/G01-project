package com.g01.ticket.modules.ticket.write.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.g01.ticket.modules.ticket.entity.Ticket;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 工单写 Mapper。放在 .mapper 包，匹配启动类的 @MapperScan("com.g01.ticket.modules.**.mapper")。
 * 与 C 的 TicketQueryMapper.xml 分工：本类只做写流程的 CAS 与幂等查询。
 * 复用 C 的 Ticket 实体，不重复定义（避免 add/add 冲突）。
 */
@Mapper
public interface TicketWriteMapper extends BaseMapper<Ticket> {

    /** 幂等查询：提交前按 requestId 判断是否已提交过。 */
    @Select("SELECT id, ticket_no, title, description, location, category_id, priority, "
            + "reporter_id, assignee_id, status, rework_count, request_id, version, "
            + "submit_time, assign_time, accept_time, finish_time, close_time, create_time, update_time "
            + "FROM ticket WHERE request_id = #{requestId} LIMIT 1")
    Ticket findByRequestId(@Param("requestId") String requestId);

    /**
     * 乐观锁 CAS。SET 里的字段全部对齐真实 schema；WHERE 带 version 是并发控制关键。
     * 返回影响行数，0 表示版本过期。
     */
    @Update("<script>" +
            "UPDATE ticket SET " +
            "status = #{patch.status}, " +
            "version = version + 1 " +
            "<if test='patch.assigneeId != null'>, assignee_id = #{patch.assigneeId}</if> " +
            "<if test='patch.reworkCount != null'>, rework_count = #{patch.reworkCount}</if> " +
            "<if test='patch.submitTime != null'>, submit_time = #{patch.submitTime}</if> " +
            "<if test='patch.assignTime != null'>, assign_time = #{patch.assignTime}</if> " +
            "<if test='patch.acceptTime != null'>, accept_time = #{patch.acceptTime}</if> " +
            "<if test='patch.finishTime != null'>, finish_time = #{patch.finishTime}</if> " +
            "<if test='patch.closeTime != null'>, close_time = #{patch.closeTime}</if> " +
            "WHERE id = #{patch.id} AND version = #{expectedVersion}" +
            "</script>")
    int updateWithVersion(@Param("patch") Ticket patch,
                          @Param("expectedVersion") int expectedVersion);

    /** 回收订单：清空处理人相关字段（CAS 已把 version +1，此处不再改 version）。 */
    @Update("UPDATE ticket SET assignee_id = NULL, assign_time = NULL, accept_time = NULL, finish_time = NULL "
            + "WHERE id = #{id} AND version = #{expectedVersion}")
    int clearAssignment(@Param("id") Long id, @Param("expectedVersion") int expectedVersion);

    /** 递增返工次数（验收不通过），与状态更新在同一事务。 */
    @Update("UPDATE ticket SET rework_count = rework_count + 1, version = version + 1 "
            + "WHERE id = #{id} AND version = #{expectedVersion}")
    int incrementRework(@Param("id") Long id, @Param("expectedVersion") int expectedVersion);

    /** 验收评分写入工单。 */
    @Update("UPDATE ticket SET score = #{score} WHERE id = #{id}")
    int updateScore(@Param("id") Long id, @Param("score") int score);

    /** 调度员编辑基础信息：带版本号 CAS，成功时 version + 1。 */
    @Update("UPDATE ticket SET title = #{title}, description = #{description}, location = #{location}, "
            + "category_id = #{categoryId}, priority = #{priority}, version = version + 1 "
            + "WHERE id = #{id} AND version = #{expectedVersion}")
    int updateBasicInfoWithVersion(@Param("id") Long id,
                                   @Param("title") String title,
                                   @Param("description") String description,
                                   @Param("location") String location,
                                   @Param("categoryId") Long categoryId,
                                   @Param("priority") Integer priority,
                                   @Param("expectedVersion") int expectedVersion);

    /** 按处理人统计历史验收评分平均分（AI 候选打分的历史评分输入）。 */
    @Select("SELECT AVG(score) FROM ticket WHERE assignee_id = #{userId} AND score IS NOT NULL")
    java.math.BigDecimal avgScoreByAssignee(@Param("userId") Long userId);

    /** 回写工程师档案的历史平均评分。 */
    @Update("UPDATE engineer SET avg_score = #{avg} WHERE user_id = #{userId}")
    int updateEngineerAvgScore(@Param("userId") Long userId, @Param("avg") java.math.BigDecimal avg);
}
