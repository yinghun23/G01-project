package com.g01.ticket.modules.master.controller;

import com.g01.ticket.common.page.PageQuery;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.master.dto.AssessmentUpdateDTO;
import com.g01.ticket.modules.master.dto.EngineerCapacityDTO;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.entity.EngineerAssessmentLog;
import com.g01.ticket.modules.master.service.EngineerAssessmentService;
import com.g01.ticket.modules.master.service.EngineerService;
import com.g01.ticket.modules.master.vo.EngineerProfileVO;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;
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

import java.util.List;

@Tag(name = "03-主数据-工程师")
@Validated
@RestController
@RequestMapping("/api/engineers")
@RequiredArgsConstructor
public class EngineerController {

    private final EngineerService engineerService;
    private final EngineerAssessmentService assessmentService;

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

    @Operation(summary = "我的能力档案", description = "仅工程师；含能力等级、从业年限、评语、评估留痕与工作量统计")
    @RequireRole(RoleCode.ENGINEER)
    @GetMapping("/me")
    public Result<EngineerProfileVO> myProfile() {
        return Result.ok(assessmentService.myProfile(UserContext.getUserId()));
    }

    @Operation(summary = "能力评估历史", description = "调度员可看全部，工程师仅能看自己")
    @RequireRole({RoleCode.ENGINEER, RoleCode.DISPATCHER})
    @GetMapping("/{id}/assessments")
    public Result<List<EngineerAssessmentLog>> assessments(@PathVariable Long id) {
        return Result.ok(assessmentService.assessments(id, UserContext.getRequired()));
    }

    @Operation(summary = "调整能力与评价", description = "仅调度员；评价分参与 AI 候选打分，每次调整写入留痕")
    @RequireRole(RoleCode.DISPATCHER)
    @PutMapping("/{id}/assessment")
    public Result<Void> updateAssessment(@PathVariable Long id, @Valid @RequestBody AssessmentUpdateDTO dto) {
        LoginUser operator = UserContext.getRequired();
        assessmentService.updateAssessment(id, dto, operator);
        return Result.ok();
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
