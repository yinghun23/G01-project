package com.g01.ticket.modules.auth.controller;

import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.auth.dto.AuditApproveDTO;
import com.g01.ticket.modules.auth.dto.AuditRejectDTO;
import com.g01.ticket.modules.auth.entity.SysUserAuditLog;
import com.g01.ticket.modules.auth.service.UserAuditService;
import com.g01.ticket.modules.auth.vo.PendingUserVO;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 工程师注册账号审核，整组接口仅调度员可访问。 */
@Tag(name = "01-认证-账号审核")
@Validated
@RestController
@RequestMapping("/api/users")
@RequireRole(RoleCode.DISPATCHER)
@RequiredArgsConstructor
public class UserAuditController {

    private final UserAuditService auditService;

    @Operation(summary = "待审核账号列表", description = "工程师注册后 status=2，状态显示为「待审核」")
    @GetMapping("/pending")
    public Result<List<PendingUserVO>> pending() {
        return Result.ok(auditService.pending());
    }

    @Operation(summary = "审核通过", description = "启用账号；工程师账号自动补建工程师档案")
    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable Long id,
                                @Valid @RequestBody(required = false) AuditApproveDTO dto) {
        auditService.approve(id, dto, UserContext.getRequired());
        return Result.ok();
    }

    @Operation(summary = "审核拒绝", description = "账号置为禁用，并记录拒绝原因")
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id,
                               @Valid @RequestBody(required = false) AuditRejectDTO dto) {
        auditService.reject(id, dto == null ? null : dto.getReason(), UserContext.getRequired());
        return Result.ok();
    }

    @Operation(summary = "审核留痕", description = "最近 100 条审核记录")
    @GetMapping("/audit-logs")
    public Result<List<SysUserAuditLog>> logs() {
        return Result.ok(auditService.logs());
    }
}
