package com.g01.ticket.modules.auth.controller;

import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.auth.dto.LoginDTO;
import com.g01.ticket.modules.auth.dto.PasswordChangeDTO;
import com.g01.ticket.modules.auth.dto.RegisterDTO;
import com.g01.ticket.modules.auth.service.AuthService;
import com.g01.ticket.modules.auth.service.UserManageService;
import com.g01.ticket.modules.auth.vo.LoginVO;
import com.g01.ticket.modules.auth.vo.UserInfoVO;
import io.swagger.v3.oas.annotations.Operation;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "01-认证", description = "注册、登录、当前用户、登出")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserManageService userManageService;

    @Operation(summary = "注册", description = "默认注册为提交人角色，密码 BCrypt 存储")
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterDTO dto) {
        authService.register(dto);
        return Result.ok();
    }

    @Operation(summary = "登录", description = "返回 JWT，后续请求头携带 Authorization: Bearer {token}")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.ok(authService.login(dto));
    }

    @Operation(summary = "当前用户", description = "解析 Token 得到用户信息")
    @GetMapping("/me")
    public Result<UserInfoVO> me() {
        return Result.ok(authService.currentUser());
    }

    @Operation(summary = "修改密码", description = "本人校验原密码后修改，写账号留痕；新密码需 8-32 位且含字母与数字")
    @PostMapping("/password")
    @RequireRole({RoleCode.REPORTER, RoleCode.ENGINEER, RoleCode.DISPATCHER})
    public Result<Void> changePassword(@Valid @RequestBody PasswordChangeDTO dto) {
        userManageService.changePassword(dto, UserContext.getRequired());
        return Result.ok();
    }

    @Operation(summary = "登出", description = "JWT 无状态，服务端仅记录日志")
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok();
    }
}
