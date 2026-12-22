package com.g01.ticket.modules.stats.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.g01.ticket.modules.stats.vo.AdoptionGroupVO;
import com.g01.ticket.modules.stats.vo.AdoptionTotalsVO;
import com.g01.ticket.modules.stats.vo.DurationGroupVO;
import com.g01.ticket.modules.stats.vo.DurationTotalsVO;
import com.g01.ticket.modules.stats.vo.EngineerResponseStat;
import com.g01.ticket.modules.stats.vo.StatusCountVO;

@Mapper
public interface StatsMapper {

    List<StatusCountVO> selectStatusCounts();

    long countTodayNew();

    long countOverdue();

    AdoptionTotalsVO selectAdoptionTotals(@Param("startTime") LocalDateTime startTime,
                                          @Param("endTime") LocalDateTime endTime);

    List<AdoptionGroupVO> selectAdoptionGroups(@Param("startTime") LocalDateTime startTime,
                                               @Param("endTime") LocalDateTime endTime);

    DurationTotalsVO selectDurationTotals();

    List<DurationGroupVO> selectDurationGroups();

    List<EngineerResponseStat> selectEngineerResponseStats();
}
