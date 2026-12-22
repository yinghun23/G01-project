package com.g01.ticket.modules.stats.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.stats.dto.StatsRangeQueryDTO;
import com.g01.ticket.modules.stats.mapper.StatsMapper;
import com.g01.ticket.modules.stats.service.StatsService;
import com.g01.ticket.modules.stats.vo.AdoptionGroupVO;
import com.g01.ticket.modules.stats.vo.AdoptionStatVO;
import com.g01.ticket.modules.stats.vo.AdoptionTotalsVO;
import com.g01.ticket.modules.stats.vo.DurationGroupVO;
import com.g01.ticket.modules.stats.vo.DurationStatVO;
import com.g01.ticket.modules.stats.vo.DurationTotalsVO;
import com.g01.ticket.modules.stats.vo.StatsOverviewVO;
import com.g01.ticket.modules.stats.vo.StatusCountVO;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    /**
     * 与 docs/requirements.md、database/schema.sql 的 5 个工单状态保持一致：
     * SUBMITTED / AI_SUGGESTED / ASSIGNED / PROCESSING / CLOSED。
     */
    private static final List<String> TICKET_STATUSES = List.of(
            "SUBMITTED", "AI_SUGGESTED", "ASSIGNED", "PROCESSING", "CLOSED");

    private final StatsMapper statsMapper;

    @Override
    public StatsOverviewVO getOverview() {
        checkDispatcher();
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (String status : TICKET_STATUSES) {
            statusCounts.put(status, 0L);
        }
        List<StatusCountVO> rows = statsMapper.selectStatusCounts();
        for (StatusCountVO row : rows) {
            statusCounts.put(row.getStatus(), row.getTicketCount());
        }
        long total = statusCounts.values().stream().mapToLong(Long::longValue).sum();
        return new StatsOverviewVO(total, statsMapper.countTodayNew(), statsMapper.countOverdue(),
                statusCounts);
    }

    @Override
    public AdoptionStatVO getAdoption(StatsRangeQueryDTO query) {
        checkDispatcher();
        validateRange(query);
        AdoptionTotalsVO totals = statsMapper.selectAdoptionTotals(
                query == null ? null : query.getStartTime(),
                query == null ? null : query.getEndTime());
        List<AdoptionGroupVO> groups = statsMapper.selectAdoptionGroups(
                query == null ? null : query.getStartTime(),
                query == null ? null : query.getEndTime());
        if (groups != null) {
            for (AdoptionGroupVO group : groups) {
                group.setAdoptionRate(normalizeRate(group.getAdoptionRate()));
                group.setRejectionRate(normalizeRate(group.getRejectionRate()));
            }
        }
        long totalCount = totals == null ? 0 : totals.getTotalCount();
        long adoptedCount = totals == null ? 0 : totals.getAdoptedCount();
        long rejectedCount = totals == null ? 0 : totals.getRejectedCount();
        BigDecimal rate = percentage(adoptedCount, totalCount);
        BigDecimal rejectionRate = normalizeRate(totals == null ? null : totals.getRejectionRate());
        return new AdoptionStatVO(totalCount, adoptedCount, rate, rejectedCount, rejectionRate, groups);
    }

    @Override
    public DurationStatVO getDuration() {
        checkDispatcher();
        DurationTotalsVO totals = statsMapper.selectDurationTotals();
        long closedCount = totals == null ? 0 : totals.getClosedCount();
        BigDecimal avgMinutes = totals == null || totals.getAvgMinutes() == null
                ? BigDecimal.ZERO : totals.getAvgMinutes().setScale(2, RoundingMode.HALF_UP);
        List<DurationGroupVO> groups = statsMapper.selectDurationGroups();
        if (groups != null) {
            for (DurationGroupVO group : groups) {
                BigDecimal value = group.getAvgMinutes();
                group.setAvgMinutes(value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                        : value.setScale(2, RoundingMode.HALF_UP));
            }
        }
        return new DurationStatVO(closedCount, avgMinutes, groups);
    }

    private void checkDispatcher() {
        LoginUser user = UserContext.getRequired();
        if (user.getRole() != RoleCode.DISPATCHER) {
            throw new BizException(ResultCode.FORBIDDEN, "统计接口仅调度员可访问");
        }
    }

    private void validateRange(StatsRangeQueryDTO query) {
        if (query == null || query.getStartTime() == null || query.getEndTime() == null) {
            return;
        }
        if (query.getStartTime().isAfter(query.getEndTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "startTime 不得晚于 endTime");
        }
    }

    private BigDecimal percentage(long numerator, long denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal normalizeRate(BigDecimal rate) {
        return (rate == null ? BigDecimal.ZERO : rate).setScale(2, RoundingMode.HALF_UP);
    }
}
