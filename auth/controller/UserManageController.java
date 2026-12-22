package com.g01.ticket.modules.auth.controller;

import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.auth.dto.UserManageDTO;
import com.g01.ticket.modules.auth.dto.UserQueryDTO;
import com.g01.ticket.modules.auth.service.UserManageService;
import com.g01.ticket.modules.auth.vo.UserManageVO;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 调度员账号管理：列表、启用/禁用、改角色、重置密码。 */
@Tag(name = "01-认证-账号管理")
@Validated
@RestController
@RequestMapping("/api/users")
@RequireRole(RoleCode.DISPATCHER)
@RequiredArgsConstructor
public class UserManageController {

    private final UserManageService userManageService;

    @Operation(summary = "账号列表", description = "支持关键词、状态、角色筛选，不返回密码")
    @GetMapping
    public Result<PageResult<UserManageVO>> list(@Valid @ParameterObject UserQueryDTO query) {
        return Result.ok(userManageService.list(query));
    }

    @Operation(summary = "管理账号", description = "一次可提交 status / roleCode / newPassword 中任意组合；每次变更都写审核留痕；不能操作自己或待审核账号")
    @PutMapping("/{id}")
    public Result<Void> manage(@PathVariable Long id, @Valid @RequestBody UserManageDTO dto) {
        userManageService.manage(id, dto, UserContext.getRequired());
        return Result.ok();
    }
}
