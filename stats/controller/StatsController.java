package com.g01.ticket.modules.stats.controller;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.stats.dto.StatsRangeQueryDTO;
import com.g01.ticket.modules.stats.service.StatsService;
import com.g01.ticket.modules.stats.vo.AdoptionStatVO;
import com.g01.ticket.modules.stats.vo.DurationStatVO;
import com.g01.ticket.modules.stats.vo.StatsOverviewVO;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Validated
@RestController
@RequestMapping("/api/stats")
@Tag(name = "07-统计", description = "概览看板、建议采纳率/驳回率、平均处理时长")
@RequireRole(RoleCode.DISPATCHER)
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @GetMapping("/overview")
    @Operation(summary = "概览看板", description = "各状态工单数、今日新增、超时未关闭数")
    public Result<StatsOverviewVO> overview() {
        return Result.ok(statsService.getOverview());
    }

    @GetMapping("/adoption")
    @Operation(summary = "建议采纳率与驳回率", description = "全局及按分类分组的采纳率、驳回率，可按建议生成时间过滤")
    public Result<AdoptionStatVO> adoption(@ParameterObject StatsRangeQueryDTO query) {
        return Result.ok(statsService.getAdoption(query));
    }

    @GetMapping("/duration")
    @Operation(summary = "平均处理时长", description = "已关闭工单按分类统计 finish_time - assign_time 的平均分钟数")
    public Result<DurationStatVO> duration() {
        return Result.ok(statsService.getDuration());
    }
}
