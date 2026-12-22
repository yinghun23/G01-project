package com.g01.ticket.modules.master.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.g01.ticket.modules.master.entity.Engineer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface EngineerMapper extends BaseMapper<Engineer> {

    @Select("SELECT COUNT(*) FROM ticket WHERE assignee_id = #{userId}")
    Long countTotalTickets(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM ticket WHERE assignee_id = #{userId} AND status = 'CLOSED'")
    Long countFinishedTickets(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM ticket WHERE assignee_id = #{userId} AND status IN ('ASSIGNED','PROCESSING')")
    Long countProcessingTickets(@Param("userId") Long userId);
}
