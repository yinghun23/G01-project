package com.g01.ticket.modules.stats.service;

import com.g01.ticket.modules.stats.dto.StatsRangeQueryDTO;
import com.g01.ticket.modules.stats.vo.AdoptionStatVO;
import com.g01.ticket.modules.stats.vo.DurationStatVO;
import com.g01.ticket.modules.stats.vo.StatsOverviewVO;

public interface StatsService {

    StatsOverviewVO getOverview();

    AdoptionStatVO getAdoption(StatsRangeQueryDTO query);

    DurationStatVO getDuration();
}
