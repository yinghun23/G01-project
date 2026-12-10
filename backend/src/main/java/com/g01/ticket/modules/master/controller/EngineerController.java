package com.g01.ticket.modules.master.controller;

import com.g01.ticket.common.page.PageQuery;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.master.dto.EngineerCapacityDTO;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.service.EngineerService;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "03-主数据-工程师")
@Validated
@RestController
@RequestMapping("/api/engineers")
@RequiredArgsConstructor
public class EngineerController {

    private final EngineerService engineerService;

    @Operation(summary = "分页查询工程师", description = "支持按姓名/技能/班组模糊搜索，按在岗与负载排序")
    @GetMapping
    public Result<PageResult<Engineer>> page(@Valid PageQuery query,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) Integer onDuty) {
        return Result.ok(engineerService.page(query, keyword, onDuty));
    }

    @Operation(summary = "工程师详情")
    @GetMapping("/{id}")
    public Result<Engineer> detail(@PathVariable Long id) {
        return Result.ok(engineerService.detail(id));
    }

    @Operation(summary = "切换在岗状态", description = "仅调度员；离岗后不再进入候选池")
    @RequireRole(RoleCode.DISPATCHER)
    @PutMapping("/{id}/duty")
    public Result<Void> updateDuty(@PathVariable Long id, @RequestParam Integer onDuty) {
        engineerService.updateDuty(id, onDuty);
        return Result.ok();
    }

    @Operation(summary = "调整处理容量", description = "仅调度员；不能低于当前负载")
    @RequireRole(RoleCode.DISPATCHER)
    @PutMapping("/{id}/capacity")
    public Result<Void> updateCapacity(@PathVariable Long id,
                                       @Valid @RequestBody EngineerCapacityDTO dto) {
        engineerService.updateCapacity(id, dto.getCapacity());
        return Result.ok();
    }
}
