package com.g01.ticket.modules.ticket.query.controller;

import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.ticket.query.dto.TicketPageQueryDTO;
import com.g01.ticket.modules.ticket.query.service.TicketQueryService;
import com.g01.ticket.modules.ticket.query.vo.RecordVO;
import com.g01.ticket.modules.ticket.query.vo.StatusLogVO;
import com.g01.ticket.modules.ticket.query.vo.TicketDetailVO;
import com.g01.ticket.modules.ticket.query.vo.TicketListItemVO;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Validated
@RestController
@RequestMapping("/api/tickets")
@Tag(name = "05-工单查询", description = "分页多条件列表、我的工单、详情、状态日志、处理记录")
@RequiredArgsConstructor
public class TicketQueryController {

    private final TicketQueryService ticketQueryService;

    @GetMapping
    @RequireRole({RoleCode.REPORTER, RoleCode.ENGINEER, RoleCode.DISPATCHER})
    @Operation(summary = "工单分页多条件列表", description = "三个角色均可浏览全部工单的简略信息；分页、筛选和排序在 SQL 中完成")
    public Result<PageResult<TicketListItemVO>> list(@Valid @ParameterObject TicketPageQueryDTO query) {
        return Result.ok(ticketQueryService.list(query));
    }

    @GetMapping("/mine")
    @RequireRole({RoleCode.REPORTER, RoleCode.ENGINEER})
    @Operation(summary = "我的工单", description = "提交人看本人提交，工程师看派给自己的工单")
    public Result<PageResult<TicketListItemVO>> mine(@Valid @ParameterObject TicketPageQueryDTO query) {
        return Result.ok(ticketQueryService.mine(query));
    }

    @GetMapping("/{id}")
    @RequireRole({RoleCode.REPORTER, RoleCode.ENGINEER, RoleCode.DISPATCHER})
    @Operation(summary = "工单联表详情", description = "归属人返回完整详情；其他角色仅返回简略信息（fullDetail=false，不含描述、联系方式、建议与处理记录）")
    public Result<TicketDetailVO> detail(
            @Parameter(description = "工单 id", required = true) @PathVariable("id") Long id) {
        return Result.ok(ticketQueryService.detail(id));
    }

    @GetMapping("/{id}/status-logs")
    @RequireRole({RoleCode.REPORTER, RoleCode.ENGINEER, RoleCode.DISPATCHER})
    @Operation(summary = "状态日志时间线", description = "按 create_time、id 升序返回")
    public Result<List<StatusLogVO>> statusLogs(
            @Parameter(description = "工单 id", required = true) @PathVariable("id") Long id) {
        return Result.ok(ticketQueryService.statusLogs(id));
    }

    @GetMapping("/{id}/records")
    @RequireRole({RoleCode.REPORTER, RoleCode.ENGINEER, RoleCode.DISPATCHER})
    @Operation(summary = "处理记录列表", description = "按 create_time、id 升序返回")
    public Result<List<RecordVO>> records(
            @Parameter(description = "工单 id", required = true) @PathVariable("id") Long id) {
        return Result.ok(ticketQueryService.records(id));
    }
}
