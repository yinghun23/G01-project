package com.g01.ticket.modules.ticket.write.controller;

import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.ticket.write.core.TicketCommand;
import com.g01.ticket.modules.ticket.write.core.TicketOperation;
import com.g01.ticket.modules.ticket.write.core.TicketRole;
import com.g01.ticket.modules.ticket.write.core.TicketWriteResult;
import com.g01.ticket.modules.ticket.write.dto.*;
import com.g01.ticket.modules.ticket.write.service.TicketWriteFacade;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 工单写接口。身份全部来自 A 的 JWT 登录上下文（UserContext），不信任前端传参。
 * 角色越权由 @RequireRole 在拦截器层拦截；业务规则由核心状态机拦截。
 */
@Validated
@RestController
@RequestMapping("/api/tickets")
@Tag(name = "07-工单写流程", description = "B：提交/建议/派单/接单/处理/验收/返工/强关")
@RequiredArgsConstructor
public class TicketWriteController {

    private final TicketWriteFacade facade;

    @PostMapping("/submit")
    @RequireRole(RoleCode.REPORTER)
    @Operation(summary = "提交工单并生成AI建议", description = "提交后由C的建议引擎同步自动生成建议，状态 SUBMITTED → AI_SUGGESTED；返回新建工单 id 以便前端直接查看建议")
    public Result<Long> submit(@Valid @RequestBody SubmitTicketDTO dto) {
        return Result.ok(facade.submitAndSuggest(dto.toCommand(), UserContext.getUserId()).getTicketId());
    }

    @PostMapping("/{id}/adopt")
    @RequireRole(RoleCode.DISPATCHER)
    @Operation(summary = "采纳AI建议", description = "标记建议已采纳并把建议工程师设为处理人，状态 AI_SUGGESTED → ASSIGNED")
    public Result<Void> adopt(@PathVariable Long id, @Valid @RequestBody AdoptDTO dto) {
        facade.adopt(id, dto.getEngineerId(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/reject")
    @RequireRole(RoleCode.DISPATCHER)
    @Operation(summary = "驳回AI建议", description = "原因必填，状态 AI_SUGGESTED → SUBMITTED")
    public Result<Void> reject(@PathVariable Long id, @Valid @RequestBody RejectDTO dto) {
        facade.reject(id, dto.getReason(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/assign")
    @RequireRole(RoleCode.DISPATCHER)
    @Operation(summary = "人工派单/改派", description = "状态 SUBMITTED 或 AI_SUGGESTED → ASSIGNED")
    public Result<Void> assign(@PathVariable Long id, @Valid @RequestBody AssignDTO dto) {
        TicketWriteResult r = facade.write(new TicketCommand()
                .op(TicketOperation.ASSIGN).ticket(id).req(dto.getRequestId())
                .target(dto.getEngineerId()).reason(dto.getReason()),
                UserContext.getRole(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/accept")
    @RequireRole(RoleCode.ENGINEER)
    @Operation(summary = "接单", description = "状态 ASSIGNED → PROCESSING")
    public Result<Void> accept(@PathVariable Long id, @Valid @RequestBody RequestDTO dto) {
        facade.write(new TicketCommand()
                        .op(TicketOperation.ACCEPT).ticket(id).req(dto.getRequestId()),
                UserContext.getRole(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/finish")
    @RequireRole(RoleCode.ENGINEER)
    @Operation(summary = "提交处理结果", description = "状态 PROCESSING 自环，写 ticket_record")
    public Result<Void> finish(@PathVariable Long id, @Valid @RequestBody ResultDTO dto) {
        facade.write(new TicketCommand()
                        .op(TicketOperation.SUBMIT_RESULT).ticket(id).req(dto.getRequestId())
                        .content(dto.getContent()),
                UserContext.getRole(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/records")
    @RequireRole(RoleCode.ENGINEER)
    @Operation(summary = "追加处理记录", description = "状态 PROCESSING 自环，只写 ticket_record")
    public Result<Void> appendRecord(@PathVariable Long id, @Valid @RequestBody ResultDTO dto) {
        facade.write(new TicketCommand()
                        .op(TicketOperation.APPEND_RECORD).ticket(id).req(dto.getRequestId())
                        .content(dto.getContent()),
                UserContext.getRole(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/verify")
    @RequireRole({RoleCode.REPORTER, RoleCode.DISPATCHER})
    @Operation(summary = "验收通过", description = "状态 PROCESSING → CLOSED；可提交 1-5 分验收评分，写回工程师历史平均评分")
    public Result<Void> verify(@PathVariable Long id, @Valid @RequestBody VerifyDTO dto) {
        facade.verify(id, dto.getRequestId(), dto.getScore(), UserContext.getRole(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/rework")
    @RequireRole({RoleCode.REPORTER, RoleCode.DISPATCHER})
    @Operation(summary = "验收不通过（返工）", description = "状态 PROCESSING 自环回流，rework_count+1，异常分支")
    public Result<Void> rework(@PathVariable Long id, @Valid @RequestBody RejectDTO dto) {
        facade.write(new TicketCommand()
                        .op(TicketOperation.ACCEPTANCE_REJECT).ticket(id).req(dto.getRequestId())
                        .reason(dto.getReason()),
                UserContext.getRole(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/recall")
    @RequireRole(RoleCode.DISPATCHER)
    @Operation(summary = "回收订单", description = "已派单/处理中 → 已提交，清空处理人，原因必填；写状态日志与处理记录，可重新派单")
    public Result<Void> recall(@PathVariable Long id, @Valid @RequestBody RejectDTO dto) {
        facade.write(new TicketCommand()
                        .op(TicketOperation.RECALL).ticket(id).req(dto.getRequestId())
                        .reason(dto.getReason()),
                UserContext.getRole(), UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/close")
    @RequireRole(RoleCode.DISPATCHER)
    @Operation(summary = "强制关闭", description = "任意非终态 → CLOSED（A 无 ADMIN 角色，由调度员执行）")
    public Result<Void> forceClose(@PathVariable Long id, @Valid @RequestBody RejectDTO dto) {
        facade.write(new TicketCommand()
                        .op(TicketOperation.FORCE_CLOSE).ticket(id).req(dto.getRequestId())
                        .reason(dto.getReason()),
                UserContext.getRole(), UserContext.getUserId());
        return Result.ok();
    }

    @PutMapping("/{id}")
    @RequireRole(RoleCode.DISPATCHER)
    @Operation(summary = "编辑工单信息", description = "仅调度员。可修改标题、问题描述、地点、分类、优先级；写操作记录，不改变工单状态")
    public Result<Void> editBasicInfo(@PathVariable Long id, @Valid @RequestBody EditTicketDTO dto) {
        facade.editBasicInfo(id, dto, UserContext.getUserId());
        return Result.ok();
    }

    @GetMapping("/{id}/actions")
    @Operation(summary = "可用操作按钮", description = "当前状态+当前角色下可执行的写操作，供前端渲染按钮")
    public Result<List<TicketOperation>> actions(@PathVariable Long id) {
        TicketRole role = TicketRole.fromCode(UserContext.getRole().name());
        return Result.ok(facade.availableOperations(id, role));
    }
}
